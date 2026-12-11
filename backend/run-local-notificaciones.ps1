#Requires -Version 5.1
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][ValidateNotNullOrEmpty()][string]$DestinatarioPrueba,
    [string]$CaPem = (Join-Path $PSScriptRoot '..\server.crt'),
    [string]$MensajeriaUrl = 'https://10.77.7.70:9443/api/v1/integracion/notificaciones',
    [string]$Origen = 'Colecturia',
    [string]$DatabaseUser = 'postgres',
    [string]$DatabaseUrl = 'jdbc:postgresql://localhost:5432/colecturia_db'
)

$ErrorActionPreference = 'Stop'
$certificadoMensajeria = (Resolve-Path -LiteralPath $CaPem).Path
if (-not (Test-Path -LiteralPath $certificadoMensajeria -PathType Leaf)) {
    throw 'CaPem debe indicar el archivo del certificado publico de Mensajeria.'
}
if ($DestinatarioPrueba -notmatch '^[^\s@]+@[^\s@]+\.[^\s@]+$') {
    throw 'Indica el correo autorizado para la prueba.'
}
$claveMensajeria = Read-Host 'Clave API de Mensajeria (entrada oculta)' -AsSecureString
if ($claveMensajeria.Length -eq 0) {
    $claveMensajeria.Dispose()
    throw 'Introduce la clave API proporcionada por el grupo 7.'
}
$entornoAnteriorMensajeria = @{}
foreach ($nombreMensajeria in @('NOTIFICACIONES_HABILITADAS','NOTIFICACIONES_URL','NOTIFICACIONES_API_KEY',
        'NOTIFICACIONES_CA_PEM','NOTIFICACIONES_ORIGEN','NOTIFICACIONES_DESTINATARIO_PERMITIDO')) {
    $entornoAnteriorMensajeria[$nombreMensajeria] = [Environment]::GetEnvironmentVariable($nombreMensajeria,'Process')
}
try {
    $env:NOTIFICACIONES_HABILITADAS = 'true'
    $env:NOTIFICACIONES_URL = $MensajeriaUrl
    $env:NOTIFICACIONES_CA_PEM = $certificadoMensajeria
    $env:NOTIFICACIONES_ORIGEN = $Origen
    $env:NOTIFICACIONES_DESTINATARIO_PERMITIDO = $DestinatarioPrueba.Trim()
    $punteroClaveMensajeria = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($claveMensajeria)
    try { $env:NOTIFICACIONES_API_KEY = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($punteroClaveMensajeria) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($punteroClaveMensajeria) }
    Write-Host "Envio habilitado unicamente para el destinatario de prueba: $DestinatarioPrueba"
    & (Join-Path $PSScriptRoot 'run-local.ps1') -DatabaseUser $DatabaseUser -DatabaseUrl $DatabaseUrl -ApplicationProfile dev-local
}
finally {
    $claveMensajeria.Dispose()
    foreach ($nombreMensajeria in $entornoAnteriorMensajeria.Keys) {
        [Environment]::SetEnvironmentVariable($nombreMensajeria,$entornoAnteriorMensajeria[$nombreMensajeria],'Process')
    }
}
