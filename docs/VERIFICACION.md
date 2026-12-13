# Verificación de CloroApp 2.2 para la EFT

Pruebas locales del 13 de diciembre de 2026. Base `origin/main` en `128cee4`. El árbol de `CloroApp-ev4` en `f0dae06` tenía cambios locales del ejercicio de clientes. Se trabajó en un worktree independiente de `eduCloroApp-eft`. Las evidencias originales en `docs/evidencias` son históricas.

## Comparación reproducida

| Métrica | Base con servidores activos | EFT con servidores activos |
|---|---:|---:|
| Android JVM | 28 aprobadas | 39 aprobadas |
| Android instrumentadas | Sin ejecución inicial | 5 aprobadas en API 37 |
| JUnit y MockMvc de backend | 5 aprobadas | 10 aprobadas, 5 por servicio |
| Líneas de lógica y adaptadores | 393/430 · 91,40 % | 571/613 · 93,15 % |
| Ramas de lógica y adaptadores | 410/694 · 59,08 % | 697/934 · 74,63 % |
| Líneas de Android completo | 393/996 · 39,46 % | 571/1447 · 39,46 % |
| Ramas de Android completo | 410/1362 · 30,10 % | 697/2004 · 34,78 % |

Se mantuvo `scripts/resumir_cobertura.py`. Agrupa `model`, `viewmodel`, `repository`, `network`, `location` y `notifications` del XML original. Las pantallas Compose, incluidos sus auxiliares visuales y de cámara, se incluyen en Android completo. Las pruebas instrumentadas se informan aparte. Por ejemplo, la notificación de sistema se verifica en el emulador y su adaptador Android marca 0/15 líneas en la prueba JVM. El mínimo del 80 % se supera en líneas de lógica. Las ramas permanecen bajo 80 %.

## Reproducir y leer los resultados

Sigue la [instalación](../README.md). Usa una base y cuentas de pruebas. Los procesos Java deben estar iniciados antes de las pruebas activas.

```powershell
$env:CLORO_LIVE_CONTROL_URL = 'http://127.0.0.1:8082'
$env:CLORO_LIVE_WEATHER = 'true'
python scripts/verificar_api.py --accounts
.\gradlew.bat :app:assembleDebug :app:createDebugUnitTestCoverageReport --rerun-tasks
python scripts/resumir_cobertura.py
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:lintDebug
```

- Con Maven en PATH, `mvn.cmd -B -f backend/pom.xml clean verify` pasó con las copias de ejecución activas en `build/servicios`. Consulta `backend/*/target/surefire-reports/`. `MigrationTest` crea el esquema V1, inserta una cuenta y verifica la actualización. No se alteraron las migraciones aplicadas.
- El script HTTP incluye registro, acceso pendiente y aprobado, 400 por intento de asignar rol público, 403 para los tres roles sin administración, 409 por duplicado, nombre, claves, código de un uso, revocación, permisos por granja, puntos, eventos idempotentes, cierre, histórico y carga y recuperación de JPEG. Conserva el ID de punto que imprime. Reinicia ambos servicios con las mismas variables y bases. Ejecuta `python scripts/verificar_api.py --recheck ID_DEL_PUNTO`. Se obtuvieron 75 respuestas esperadas y 5 posteriores al reinicio en H2 de archivo y en dos instancias portátiles de MySQL 8.4.13. También se reiniciaron las bases MySQL y se consultaron `accounts` y `records`. Docker Compose quedó sin ejecutar en este PC.
- `LiveControlTest` necesita `CLORO_LIVE_CONTROL_URL`, `CLORO_DEMO_PASSWORD`, `CLORO_ADMIN_PASSWORD` y `SPRING_PROFILES_ACTIVE=demo`. `NetworkTest.liveWeatherOverHttps` necesita `CLORO_LIVE_WEATHER=true` e Internet. Sin esas variables pueden omitirse hasta tres pruebas. La primera corrida de la base omitió una y se repitió con ambos servidores activos.
- JUnit Android genera `app/build/test-results/testDebugUnitTest/`. JaCoCo genera `app/build/reports/coverage/test/debug/index.html` y `report.xml`. Las pruebas de emulador se resumen en `app/build/reports/androidTests/connected/debug/`. Lint terminó con 0 errores, 47 advertencias y 5 sugerencias. Incluye actualizaciones de bibliotecas, catálogo de versiones, EXIF, recursos sin uso y SDK objetivo.
- `FieldTest` verificó mensajes individuales de acceso, escritura en SharedPreferences con otra instancia del repositorio, JPEG mediante FileProvider y una única notificación activa al repetir un ID. También pasó la prueba preexistente de contexto.

## Recorrido del APK académico

En un AVD limpio con perfil Pixel 6 y Android 17 se instaló y abrió el APK firmado. Se usó `10.0.2.2:8082`. Una petición a `127.0.0.1:8082/v3/api-docs` desde el emulador con ADB reverse devolvió 200.

1. Se solicitó un alta desde la interfaz y se confirmó en Identity que quedó inactiva y sin granjas. Otra cuenta de prueba de F1 modificó su nombre en Mi perfil y se verificó el cambio desde administración.
2. En P03 se capturó una posición simulada de Santiago con precisión declarada de 5 m. El clima se mostró en pantalla. Una lectura de 1,23 ppm quedó crítica en el servidor con coordenadas y persistió tras reinicio. El sistema registró una notificación en `cloro_alerts`.
3. Se capturó una foto con la cámara virtual, se visualizó tras actualizar el APK, se envió, se consultó la lista de evidencia y se comprobó un archivo en el servidor. Cancelar otra captura conservó la anterior.
4. En modo avión se registró 4,17 ppm. Actualizar indicó falta de conexión y un evento pendiente. El servidor aún carecía de esa lectura. Tras forzar el cierre, restaurar la red e iniciar sesión otra vez, la consulta remota devolvió una sola lectura nueva y mantuvo la crítica anterior.
5. La firma v2 y `zipalign -c -v 4` pasaron en ambas variantes. `aapt` confirmó versión 2.2, código 5 y HTTP solo para la variante académica entre las dos release. SHA-256 del APK académico `15328B25D37EB70216E02FF031D2151F2474BAAAC3F17234E97DE3EFB19A22BA`. Huella SHA-256 del certificado `E186413B90402DEF716AB6EC8507633FCC77C1506CE4FD07719340B49B0EDE1C`.

No se dispuso de teléfono físico. Quedan por comprobar la entrega de las notificaciones en hardware, el recorrido por todos los tamaños, el acceso aproximado en un dispositivo real, la navegación al tocar la notificación y el despliegue HTTPS. La aprobación y recuperación completas se probaron por HTTP y Retrofit. No se recorrió manualmente cada interacción del administrador.
