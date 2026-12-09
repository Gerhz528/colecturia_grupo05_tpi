#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$DatabaseUser = 'postgres',
    [string]$DatabaseUrl = 'jdbc:postgresql://localhost:5432/colecturia_db'
)

$ErrorActionPreference = 'Stop'
if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    throw 'Configura JAVA_HOME con la carpeta de tu JDK antes de continuar.'
}

$databasePassword = Read-Host "Contrasena de PostgreSQL para $DatabaseUser (entrada oculta)" -AsSecureString
if ($databasePassword.Length -eq 0) {
    $databasePassword.Dispose()
    throw 'Introduce tu contrasena local de PostgreSQL.'
}

$previousEnvironment = @{}
foreach ($variableName in @('SPRING_DATASOURCE_URL', 'SPRING_DATASOURCE_USERNAME', 'SPRING_DATASOURCE_PASSWORD',
        'SPRING_PROFILES_ACTIVE', 'SPRING_PROFILES_INCLUDE', 'RUN_POSTGRES_INTEGRATION')) {
    $previousEnvironment[$variableName] = [Environment]::GetEnvironmentVariable($variableName, 'Process')
}

Push-Location -LiteralPath $PSScriptRoot
try {
    $env:SPRING_DATASOURCE_URL = $DatabaseUrl
    $env:SPRING_DATASOURCE_USERNAME = $DatabaseUser
    $env:SPRING_PROFILES_ACTIVE = 'postgres-integration'
    $env:SPRING_PROFILES_INCLUDE = ''
    $env:RUN_POSTGRES_INTEGRATION = 'true'
    $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($databasePassword)
    try {
        $env:SPRING_DATASOURCE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    }

    Write-Host 'Ejecutando 5 pruebas de cobros contra PostgreSQL con datos sinteticos y rollback.'
    Write-Host 'La prueba valida el esquema existente; no ejecuta scripts de creacion ni migraciones.'
    & .\mvnw.cmd --batch-mode --no-transfer-progress '-Dtest=CobroPostgresIT' '-Dsurefire.useManifestOnlyJar=false' test
    if ($LASTEXITCODE -ne 0) {
        throw "Las pruebas terminaron con codigo $LASTEXITCODE. Comparte el resultado de error para revisarlo."
    }
}
finally {
    foreach ($variableName in $previousEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($variableName, $previousEnvironment[$variableName], 'Process')
    }
    $databasePassword.Dispose()
    Pop-Location
}
