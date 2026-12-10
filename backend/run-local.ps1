#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$DatabaseUser = 'postgres',
    [string]$DatabaseUrl = 'jdbc:postgresql://localhost:5432/colecturia_db',
    [ValidateSet('dev-local', 'oidc')][string]$ApplicationProfile = 'dev-local'
)

$ErrorActionPreference = 'Stop'

if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    throw 'Configura JAVA_HOME con la carpeta de tu JDK 21 antes de continuar.'
}

$databasePassword = Read-Host "Contrasena de PostgreSQL para $DatabaseUser (entrada oculta)" -AsSecureString
if ($databasePassword.Length -eq 0) {
    $databasePassword.Dispose()
    throw 'Introduce tu contrasena local de PostgreSQL.'
}

$previousEnvironment = @{}
foreach ($variableName in @('SPRING_DATASOURCE_URL', 'SPRING_DATASOURCE_USERNAME', 'SPRING_DATASOURCE_PASSWORD', 'SPRING_PROFILES_ACTIVE')) {
    $previousEnvironment[$variableName] = [Environment]::GetEnvironmentVariable($variableName, 'Process')
}

Push-Location -LiteralPath $PSScriptRoot
try {
    $env:SPRING_DATASOURCE_URL = $DatabaseUrl
    $env:SPRING_DATASOURCE_USERNAME = $DatabaseUser
    $env:SPRING_PROFILES_ACTIVE = $ApplicationProfile
    $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($databasePassword)
    try {
        $env:SPRING_DATASOURCE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
    }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    }

    Write-Host 'Iniciando backend en http://localhost:8081. Para detenerlo: Ctrl+C.'
    Write-Host "Perfil de la aplicacion: $ApplicationProfile"
    Write-Host 'Spring ejecutara db/schema.sql para crear las tablas que falten.'
    & .\mvnw.cmd 'spring-boot:run'
    if ($LASTEXITCODE -ne 0) {
        throw "El backend termino con codigo $LASTEXITCODE. Revisa el error anterior."
    }
}
finally {
    foreach ($variableName in $previousEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($variableName, $previousEnvironment[$variableName], 'Process')
    }
    $databasePassword.Dispose()
    Pop-Location
}
