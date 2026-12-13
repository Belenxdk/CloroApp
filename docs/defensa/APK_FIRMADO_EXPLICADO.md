# Generar, verificar y explicar la firma

En `app/build.gradle.kts` localiza `applicationId=com.example.cloroapp`, `versionCode=5`, `versionName=2.2`, mínimo 24 y objetivo 36. La configuración `academic` se crea al definir `CLORO_KEYSTORE`. Para actualizar una instalación se necesita el mismo certificado. Si el teléfono ya tiene una compilación de otro firmante, usa un emulador limpio para conservar sus datos.

## Opción de laboratorio en Windows

```powershell
.\scripts\CloroApp.ps1 Firma -ClaveLocal -HttpAcademico
$apk = 'build\entrega\CloroApp-2.2-academica.apk'
$bt = "$env:LOCALAPPDATA\Android\Sdk\build-tools\36.0.0"
& "$bt\apksigner.bat" verify --verbose --print-certs $apk
& "$bt\zipalign.exe" -c -v 4 $apk
Get-FileHash $apk -Algorithm SHA256
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r $apk
```

`scripts/ClaveAcademica.ps1` crea o reutiliza `%LOCALAPPDATA%\CloroApp\DSY1105\equipo5.jks`, alias `cloro-academic`, RSA 3072. El archivo `equipo5.dpapi` cifra la credencial para el mismo usuario de Windows. Conserva ambos de forma privada. El archivo DPAPI aislado no sirve para restaurar la clave en otro PC. Para distribución académica acordar con el docente la custodia de la llave y un canal privado. No usar una clave de producción ni publicar credenciales.

`Firma` comprueba el certificado y la alineación, copia el resultado y calcula la huella del archivo. El resumen SHA-256 del archivo cambia si varía el APK. La huella del certificado identifica al firmante. Para el emulador, la variante de laboratorio permite HTTP. Al omitir `-HttpAcademico` la salida es `build/entrega/CloroApp-2.2.apk` y requiere HTTPS en modo conectado.

## JKS dedicado administrado por el equipo

Genera uno solo si se necesita otra identidad de firma. Introduce los secretos en las solicitudes interactivas de keytool. Con un JKS ya autorizado omite la generación.

```powershell
keytool -genkeypair -alias cloro-academic -keyalg RSA -keysize 3072 -validity 3650 -storetype JKS -keystore "$HOME\Cloro-EFT.jks"
$env:CLORO_KEYSTORE = "$HOME\Cloro-EFT.jks"
$env:CLORO_KEY_ALIAS = 'cloro-academic'
$env:CLORO_STORE_PASSWORD = [Net.NetworkCredential]::new('',(Read-Host 'JKS' -AsSecureString)).Password
$env:CLORO_KEY_PASSWORD = [Net.NetworkCredential]::new('',(Read-Host 'Llave' -AsSecureString)).Password
.\scripts\CloroApp.ps1 Firma -HttpAcademico
Remove-Item Env:CLORO_STORE_PASSWORD, Env:CLORO_KEY_PASSWORD
```

Explica en voz alta qué protege la llave, qué comprueba el instalador y por qué `assembleDebug` no acredita la firma release.
