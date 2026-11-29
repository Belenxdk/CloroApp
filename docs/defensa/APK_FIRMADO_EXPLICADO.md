# Firma del APK

1. Comprueba el `applicationId`, `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Genera un JKS académico con keytool y un alias identificable.
3. Define `CLORO_KEYSTORE`, `CLORO_STORE_PASSWORD`, `CLORO_KEY_ALIAS` si corresponde y `CLORO_KEY_PASSWORD` en tu sesión.
4. Ejecuta `.\gradlew.bat :app:assembleRelease`. En el laboratorio, el servidor usa HTTP y requiere `-PcloroAcademicHttp=true`.
5. Ejecuta `apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`.
6. Entrega APK y JKS por el canal privado indicado. Una nueva versión necesita el mismo certificado y un versionCode mayor.

Explica que Gradle firma el APK con la llave privada. Android verifica la firma y usa la identidad del certificado para aceptar instalaciones posteriores como actualizaciones.
