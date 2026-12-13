> **Archivo histórico de evaluaciones previas.** Para la EFT DSY1105 consulta la matriz vigente y la verificación técnica en la documentación del proyecto. Los resultados y comandos originales de este archivo pertenecen a otra revisión.

# Informe final · CloroApp 2.2

Eduardo Aguirre Flores y Belén Conalef · DSY1105 · Duoc UC · 29 de noviembre de 2026

La actualización se realizó en la rama local `evaluaciones-4-5` desde `0df414d` de `appFuncional`. Los avances y referencias originales se conservaron. La evaluación de cada indicador, sus archivos, ponderaciones, pruebas y pendientes está en [MATRIZ_RUBRICA.md](MATRIZ_RUBRICA.md).

## Resultados de ejecución

| Verificación | Resultado observado |
|---|---|
| Compilación Spring Boot | `mvn -f backend/pom.xml package` correcto. JAR ejecutables `backend/identity/target/identity-2.2.0.jar` y `backend/control/target/control-2.2.0.jar`. |
| Suite Spring Boot | 5 aprobadas, 0 fallidas, 0 omitidas. Identidad 1, Control 4. |
| Identidad · 8081 | Arrancó con H2 y MySQL. Inicio de sesión, perfil, granjas y revocación comprobados por HTTP. |
| Control · 8080 | Arrancó con H2 y MySQL. Puntos, ingreso y corrección de lecturas, acciones, alertas, foto binaria, validación de permisos y escenario de reintento. Cada base registró 42 respuestas HTTP esperadas y 5 tras reiniciar Control. |
| MySQL 8.4.7 | MySQL nativo en puerto de prueba 3309 con dos bases y usuarios separados. Flyway creó ambos esquemas. Persistieron punto archivado, dos mediciones, alerta cerrada y JPEG tras reiniciar Control. |
| API externa | Solicitud HTTPS real a Open-Meteo respondió 200 con fecha 2026-11-29 12:45 local, 26,3 °C, humedad 47%, precipitación 0 mm y código WMO 1 para coordenadas de QA. |
| Pruebas Android | 28 aprobadas, 0 fallidas y 0 omitidas. Incluye la prueba `LiveControlTest` contra ambos servicios Spring Boot en ejecución con H2. |
| Cobertura JaCoCo | Lógica y adaptadores 91,40% de líneas (393/430) y 59,08% de ramas (410/694). Android completo 39,46% de líneas (393/996) y 30,10% de ramas (410/1362). |
| Compilación Android | `assembleDebug`, `assembleRelease` y tareas de prueba y cobertura terminaron correctamente. Gradle 9.4.1, AGP 9.2.1, JDK 21, compileSdk/targetSdk 36, minSdk 24. |
| APK release | `app/build/outputs/apk/release/app-release.apk`. Paquete `com.example.cloroapp`, versionCode 4 y versionName 2.2. |
| Firma y alineación | `apksigner verify --verbose --print-certs` y `zipalign -c -p 4` correctos. V2, 1 firmante RSA 3072. El certificado y el hash del APK se conservan en la carpeta de evidencias. |
| Instalación Android | `adb install -r` devolvió `no devices/emulators found`. El emulador informó que KVM requiere vmx o svm. |
| Backend Python conservado | 9 pruebas aprobadas, 0 fallidas mediante `python3 -m unittest discover -s mock_api -v`. |
| PowerShell | Se ejecutaron Requisitos, Bases, Iniciar, Verificar, Evidencias, Firma y Detener en PowerShell 7.5.4 de Linux. La variante Windows se documentó y queda pendiente de ejecución en ese sistema. |

[Registros y respuestas de ejecución](docs/evidencias/README.md)

## Lectura de la cobertura

El informe completo HTML y XML incluye todos los paquetes instrumentados. El subtotal de **lógica y adaptadores** usa los contadores de `model`, `repository`, `network`, `viewmodel`, `location` y `notifications`. Abarca dominio, transporte, almacenamiento, estado de pantalla y adaptadores de ubicación/notificación. Las pantallas Compose, navegación, tema y actividad se observan en el total completo. El archivo `scripts/resumir_cobertura.py` calcula ambos resultados a partir del mismo XML. La cobertura de ramas se informa por separado.

## Decisiones y limitaciones

- Se conservó el contrato de snapshots y eventos de Android para reutilizar la sincronización existente. Las reglas del servidor son autoritativas. El cierre de alerta y los cambios de lecturas aplican una transacción por punto.
- Identidad y Control tienen bases independientes. Alertas y acciones viven junto con las lecturas para actualizar su estado en una transacción. Las ubicaciones viajan como parte de cada medición y las fotos tienen un recurso JPEG por punto.
- Se ajustaron Navigation y Lifecycle a versiones compatibles con el SDK 36 instalable. La versión release académica se construyó con HTTP habilitado para el laboratorio y se firma con una llave dedicada. El valor predeterminado de release exige HTTPS.
- La validación JVM y HTTP cubre el contrato con Retrofit, los permisos de dominio y las reglas de ubicación. Cámara, permisos del sistema, GPS del dispositivo, navegación y notificaciones quedan pendientes de prueba de ejecución en hardware.
- La cola conserva cambios tras fallas de red mientras hay una sesión iniciada. Iniciar sesión de nuevo requiere el servicio de identidad. El envío de fotos es explícito.
- Se conservaron los fuentes Python y su esquema SQLite como referencia. El repositorio carecía de una base histórica publicada. Una importación de una base externa real sigue pendiente.
- Se prepararon 22 ejercicios y la planificación para Trello. Los responsables y la actividad del tablero requieren evidencia de los integrantes. Se conservó íntegro el remoto.

## Archivos y entrega

- [Archivos añadidos o modificados frente a appFuncional](docs/evidencias/archivos.txt).
- [Guía de defensa y simulacro](docs/defensa/GUIA_DEFENSA.md).
- APK firmado `/workspace/shared/downloads/CloroApp/CloroApp-2.2.apk` y JKS `/workspace/shared/downloads/CloroApp/CloroApp-academica.jks`. La contraseña del JKS y de su llave se guardó aparte, en `/workspace/scratch/cloro-qa/CLORO_STORE_PASSWORD`. Se prepararon los informes JaCoCo y JUnit en `Informes-cobertura-y-pruebas.zip` junto al APK.
- Informes HTML/XML en `app/build/reports/coverage/test/debug/`. Los JUnit XML se generan en `app/build/test-results/testDebugUnitTest/` y en `backend/*/target/surefire-reports/`.

## Reproducir

Desde la raíz, con JDK 21, Maven, SDK 36 y Build Tools 36.0.0:

```powershell
$env:CLORO_DEMO_PASSWORD = Read-Host 'Contraseña de la base de laboratorio'
$env:CLORO_SEED = 'true'
.\scripts\CloroApp.ps1 -Accion Configurar
.\scripts\CloroApp.ps1 -Accion Bases
.\scripts\CloroApp.ps1 -Accion Iniciar
.\scripts\CloroApp.ps1 -Accion Verificar
$env:CLORO_LIVE_CONTROL_URL = 'http://127.0.0.1:8080'
.\scripts\CloroApp.ps1 -Accion Pruebas
.\scripts\CloroApp.ps1 -Accion Cobertura
.\scripts\CloroApp.ps1 -Accion Compilar
.\scripts\CloroApp.ps1 -Accion Evidencias
.\scripts\CloroApp.ps1 -Accion Detener
```

Para MySQL, proporciona las dos contraseñas de la base y añade `-Base MySQL` a `Bases`, `Iniciar` y `Detener`. Para compilar la release firmada, define las variables de firma del [README](README.md) y ejecuta `.\scripts\CloroApp.ps1 -Accion Firma -HttpAcademico`.
