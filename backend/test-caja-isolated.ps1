#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$PostgresBin = 'C:\Program Files\PostgreSQL\16\bin',
    [ValidateRange(1024,65535)][int]$Port = 55433,
    [string]$InitialSchema = ''
)

$ErrorActionPreference = 'Stop'
if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    throw 'Configura JAVA_HOME con la carpeta del JDK antes de continuar.'
}
foreach ($program in @('initdb.exe','pg_ctl.exe','createdb.exe','psql.exe')) {
    if (-not (Test-Path -LiteralPath (Join-Path $PostgresBin $program))) {
        throw "No se encontro $program en $PostgresBin. Ajusta -PostgresBin."
    }
}
if (Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue) {
    throw "El puerto $Port ya esta ocupado. Elige otro con -Port."
}

# Cluster nuevo por ejecucion, sin conexion a la base de trabajo en 5432.
$testDirectory = Join-Path $PSScriptRoot ('target\pg-bloque2-' + [Guid]::NewGuid().ToString('N'))
$dataDirectory = Join-Path $testDirectory 'data'
New-Item -ItemType Directory -Path $testDirectory -Force | Out-Null
$previousEnvironment = @{}
foreach ($name in @('SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD',
        'SPRING_PROFILES_ACTIVE','SPRING_PROFILES_INCLUDE','RUN_POSTGRES_INTEGRATION',
        'RUN_CAJA_POSTGRES_ISOLATED','CAJA_ISOLATED_DATA_DIRECTORY','NOTIFICACIONES_HABILITADAS')) {
    $previousEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}
$started = $false
$schemaFile = if ($InitialSchema) { (Resolve-Path -LiteralPath $InitialSchema).Path }
              else { Join-Path $PSScriptRoot 'src\main\resources\db\schema.sql' }
Push-Location -LiteralPath $PSScriptRoot
try {
    & (Join-Path $PostgresBin 'initdb.exe') -D $dataDirectory -U postgres -A trust -E UTF8 --no-locale > (Join-Path $testDirectory 'initdb.log') 2>&1
    if ($LASTEXITCODE -ne 0) { throw "Fallo initdb. Revisa $testDirectory\initdb.log" }
    & (Join-Path $PostgresBin 'pg_ctl.exe') -D $dataDirectory -l (Join-Path $testDirectory 'postgres.log') -o "-p $Port -h 127.0.0.1" -w start
    if ($LASTEXITCODE -ne 0) { throw "No se pudo iniciar PostgreSQL aislado. Revisa $testDirectory\postgres.log" }
    $started = $true
    & (Join-Path $PostgresBin 'createdb.exe') -h 127.0.0.1 -p $Port -U postgres colecturia_db
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear la base aislada.' }
    & (Join-Path $PostgresBin 'psql.exe') -X -h 127.0.0.1 -p $Port -U postgres -d colecturia_db -v ON_ERROR_STOP=1 -f $schemaFile
    if ($LASTEXITCODE -ne 0) { throw 'Fallo la creacion del esquema aislado.' }
    # Aviso historico: debe sobrevivir a la migracion sin entrar a la cola de envios.
    & (Join-Path $PostgresBin 'psql.exe') -X -h 127.0.0.1 -p $Port -U postgres -d colecturia_db -v ON_ERROR_STOP=1 -c "INSERT INTO notificacion(id,tipo,mensaje,enviada_en) VALUES ('00000000-0000-4000-8000-000000000704','MIGRACION_PRUEBA','Aviso historico conservado','2026-01-02 03:04:05');"
    if ($LASTEXITCODE -ne 0) { throw 'Fallo la preparacion del aviso historico.' }
    # Las migraciones deben poder repetirse sobre una instalacion nueva o anterior.
    foreach ($migration in @('20261208_02_caja_idempotencia.sql', '20261209_03_comprobantes.sql', '20261211_04_notificaciones.sql')) {
        foreach ($attempt in 1..2) {
            & (Join-Path $PostgresBin 'psql.exe') -X -h 127.0.0.1 -p $Port -U postgres -d colecturia_db -v ON_ERROR_STOP=1 -f (Join-Path 'src\main\resources\db\migrations' $migration)
            if ($LASTEXITCODE -ne 0) { throw "Fallo la migracion $migration en el intento $attempt." }
        }
    }
    $env:SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:${Port}/colecturia_db?connectTimeout=5&socketTimeout=30"
    $env:SPRING_DATASOURCE_USERNAME = 'postgres'
    $env:SPRING_DATASOURCE_PASSWORD = ''
    $env:SPRING_PROFILES_ACTIVE = 'postgres-integration'
    $env:SPRING_PROFILES_INCLUDE = ''
    $env:RUN_POSTGRES_INTEGRATION = 'true'
    $env:RUN_CAJA_POSTGRES_ISOLATED = 'true'
    $env:CAJA_ISOLATED_DATA_DIRECTORY = $dataDirectory
    $env:NOTIFICACIONES_HABILITADAS = 'false'
    Write-Host "Ejecutando las pruebas en PostgreSQL aislado, puerto $Port."
    & .\mvnw.cmd --batch-mode --no-transfer-progress '-Dtest=CobroServiceTests,CobroControllerTests,AccesoCajaServiceTests,IdempotenciaCobroServiceTests,TurnoCajaControllerTests,CobroPostgresIT,CajaPostgresIT,ComprobantePdfServiceTests,ComprobantesSecurityTests,ComprobantePostgresIT,IdentidadOperacionServiceTests,IntegracionLocalPostgresIT,ClienteMensajeriaTests,NotificacionesPostgresIT' '-Dsurefire.useManifestOnlyJar=false' test
    if ($LASTEXITCODE -ne 0) { throw "Las pruebas terminaron con codigo $LASTEXITCODE." }
}
finally {
    if ($started) {
        & (Join-Path $PostgresBin 'pg_ctl.exe') -D $dataDirectory -m fast -w stop
        if ($LASTEXITCODE -ne 0) { Write-Warning "No se pudo detener el cluster aislado en $dataDirectory" }
    }
    foreach ($name in $previousEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($name, $previousEnvironment[$name], 'Process')
    }
    Pop-Location
    # Se conservan los logs y el cluster detenido bajo target/ (ignorado por Git).
    Write-Host "Archivos de diagnostico: $testDirectory"
}
