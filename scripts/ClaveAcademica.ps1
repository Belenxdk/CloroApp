# Uso interno de CloroApp.ps1 Firma -ClaveLocal. Solo para la entrega de laboratorio.
if ([Environment]::OSVersion.Platform -ne [PlatformID]::Win32NT) { throw 'La clave local requiere Windows.' }
Add-Type -AssemblyName System.Security
$carpeta = Join-Path $env:LOCALAPPDATA 'CloroApp/DSY1105'
$almacen = Join-Path $carpeta 'equipo5.jks'
$proteccion = Join-Path $carpeta 'equipo5.dpapi'
$env:CLORO_KEYSTORE = $almacen
$env:CLORO_KEY_ALIAS = 'cloro-academic'
if ((Test-Path $almacen) -and !(Test-Path $proteccion)) {
    throw 'Existe un JKS sin credencial asociada. Se conserva sin cambios. Usa variables de firma externas.'
}
if (!(Test-Path $proteccion)) {
    New-Item -ItemType Directory -Force -Path $carpeta | Out-Null
    $bytes = New-Object byte[] 32
    $azar = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $azar.GetBytes($bytes) } finally { $azar.Dispose() }
    $archivo = [IO.File]::Open($proteccion, 'CreateNew', 'Write')
    try {
        $cifrado = [Security.Cryptography.ProtectedData]::Protect($bytes,$null,'CurrentUser')
        $archivo.Write($cifrado,0,$cifrado.Length)
    } finally { $archivo.Dispose() }
}
$privado = [Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($proteccion),$null,'CurrentUser')
$env:CLORO_STORE_PASSWORD = [Convert]::ToBase64String($privado)
$env:CLORO_KEY_PASSWORD = $env:CLORO_STORE_PASSWORD
if (!(Test-Path $almacen)) {
    Ejecutar 'keytool' @('-genkeypair','-storetype','JKS','-keystore',$almacen,'-alias',$env:CLORO_KEY_ALIAS,
        '-storepass:env','CLORO_STORE_PASSWORD','-keypass:env','CLORO_KEY_PASSWORD','-keyalg','RSA',
        '-keysize','3072','-validity','3650','-dname','CN=CloroApp EFT,OU=Equipo 5,O=Laboratorio DSY1105,C=CL')
}
Write-Host "JKS de laboratorio en $almacen"
