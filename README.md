# CloroApp 2.2

Eduardo Aguirre Flores y Belén Conalef · DSY1105 · Duoc UC

CloroApp registra cloro libre en puntos de control de granjas. Permite visualizar tendencias, investigar desviaciones, documentar acciones correctivas y exportar el histórico. Los umbrales y perfiles de demostración pertenecen al caso académico. Los valores y protocolos específicos de la empresa permanecen pendientes de validación.

## Ejecutar en Windows

Instala Android Studio, SDK 36 y Build Tools 36.0.0, JDK 21 LTS, Maven 3.9+, Git, Python 3.10+ y PowerShell 7 (recomendado). Para MySQL agrega Docker Compose v2. Abre PowerShell en el directorio raíz.

```powershell
$env:JAVA_HOME = 'C:\ruta\a\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:CLORO_DEMO_PASSWORD = Read-Host 'Contraseña para inicializar cuentas demo del servidor'
$env:CLORO_SEED = 'true'
.\scripts\CloroApp.ps1 -Accion Configurar
.\scripts\CloroApp.ps1 -Accion Requisitos
.\scripts\CloroApp.ps1 -Accion Bases
.\scripts\CloroApp.ps1 -Accion Iniciar
.\scripts\CloroApp.ps1 -Accion Verificar
.\scripts\CloroApp.ps1 -Accion Pruebas
.\scripts\CloroApp.ps1 -Accion Cobertura
.\scripts\CloroApp.ps1 -Accion Compilar
```

Usa `-Accion Detener` para detener los Java iniciados por el script. Las cuentas solo se crean en una base vacía. Si se vuelve a ejecutar con una contraseña distinta, se conserva la contraseña original.

### MySQL

Configura `CLORO_IDENTITY_DB_PASSWORD` y `CLORO_CONTROL_DB_PASSWORD` con valores locales distintos. Repite `Bases`, `Iniciar` y, al terminar, `Detener` con `-Base MySQL`. Compose inicia dos instancias MySQL 8.4 con volúmenes independientes. Flyway crea el esquema. H2 utiliza archivos separados bajo `data/` y las pruebas de Maven utilizan bases en memoria. Fuera del script se pueden configurar `DB_URL`, `DB_USER` y `DB_PASSWORD` por proceso. Consulta los puertos y variables en [API y persistencia](docs/API.md).

### Android

Abre la raíz en Android Studio, configura Gradle JDK 21 y ejecuta el módulo `app`. En un emulador selecciona **Conexión** en el login, desactiva la demo local y usa `http://10.0.2.2:8082`. En un teléfono conectado por USB y habilitado para depuración, ejecuta `adb reverse tcp:8082 tcp:8082` y configura `http://127.0.0.1:8082`. La compilación debug y la release con `-HttpAcademico` aceptan HTTP para la red de laboratorio. Una release con configuración predeterminada requiere HTTPS. Mantén Identidad en loopback al exponer Control en una red privada o tras un proxy TLS.

| Rol | Cuenta de ejemplo | Operaciones |
|---|---|---|
| Operario | operario1@cloro.demo | Medir y registrar acciones en su granja |
| Supervisor | supervisor1@cloro.demo | Operar, corregir, cerrar alertas y administrar puntos conectados |
| Jefatura | jefatura1@cloro.demo | Consultar todas las granjas y exportar CSV |

En modo local la contraseña común ficticia es `Cloro2026!`. En modo conectado se usa `CLORO_DEMO_PASSWORD` configurada cuando se inicializó Identidad. Existen nueve operarios, tres supervisores y tres usuarios de jefatura. La configuración de demostración local se conserva en `company_config.json`.

## Flujo de operación

1. Como operario, registra una lectura de 1,50 ppm en P01 y guarda. Pulsa **Actualizar** en modo conectado para sincronizar de inmediato. También se actualiza automáticamente con la app visible.
2. En **Seguimiento**, registra la verificación y acción. Guarda una lectura normal posterior, por ejemplo 4,00 ppm. Sincroniza antes de cambiar de usuario.
3. Como supervisor, reconoce o cierra la alerta. El cierre requiere la acción y una lectura normal reciente tomada después de ella. Las correcciones añaden una lectura vinculada a la original.
4. En **Puntos → Administrar puntos**, crea, edita y archiva un punto como supervisor conectado. El histórico sigue visible después del archivo.
5. Como jefatura, filtra granja, punto y período en Reportes. Exporta el CSV para abrir en Excel.
6. Para probar trabajo offline, inicia sesión con red, activa **Sin conexión simulada**, guarda una lectura, desactiva la opción y pulsa **Actualizar**. El servidor vuelve a validar los datos al recibirlos.

### Cámara, ubicación y clima

En **Punto → Seguimiento**, Operario y Supervisor pueden capturar fotos con la aplicación de cámara. La foto se guarda en almacenamiento privado con la fecha y se comprime a JPEG. En modo conectado se puede enviar y recuperar evidencia por punto. Control valida sesión, rol y granja para las operaciones de evidencia.

En **Punto → Control**, **Capturar ubicación opcional** solicita ubicación aproximada o precisa. Las coordenadas, la precisión y la fecha se guardan dentro de la medición y aparecen en Histórico. Se puede retirar la ubicación antes de guardar. Para el emulador, asigna una ubicación en Extended Controls y concede el permiso en la app. En un teléfono, activa ubicación y concede acceso mientras usas CloroApp.

**Consultar clima de esta ubicación** envía las coordenadas recién capturadas a Open-Meteo mediante una interfaz Retrofit independiente. Presenta temperatura, humedad, precipitación, condición y hora local de la API. Es una consulta ambiental independiente del valor de cloro y la app permite guardar aunque el clima falle.

## Arquitectura y tecnologías

Kotlin y Jetpack Compose en Android. El `CloroViewModel` reúne estados reactivos y coordina reglas y operaciones. `CloroRepository` centraliza persistencia local, caché por servidor y usuario, cola de eventos y servicios Retrofit. OkHttp incorpora el token al servicio propio y fija tiempos de espera. El contrato retrocompatible de snapshots usa `Codec` para almacenamiento y transporte. Open-Meteo usa Gson. La cámara se delega a Android con FileProvider y la ubicación usa LocationManager.

Identidad y Control son microservicios independientes Maven/Spring Boot con Java 21. Identidad valida contraseñas con BCrypt y emite sesiones opacas. Control consulta la sesión y aplica permisos y granjas antes de operar. Mantiene mediciones y alertas en la misma transacción para evitar estados intermedios. Usa Spring Data JPA para granjas, galpones, puntos, registros y eventos, y JDBC para la evidencia binaria. Cada servicio tiene su propia base de datos.

[Diagramas de arquitectura, navegación, datos y relaciones](docs/DIAGRAMAS.md) · [Listado de endpoints, permisos y ejemplos](docs/API.md)

## Pruebas, cobertura y APK

`mvn -f backend/pom.xml test` ejecuta pruebas JUnit y pruebas HTTP con MockMvc y H2. `.\gradlew.bat :app:testDebugUnitTest` prueba el modelo Android y las integraciones Retrofit con MockWebServer. `.\gradlew.bat :app:createDebugUnitTestCoverageReport` genera informes JaCoCo HTML y XML en `app/build/reports/coverage/test/debug/`. `py scripts/resumir_cobertura.py` muestra el total y el alcance de lógica y adaptadores. Para incluir la prueba Retrofit contra servicios levantados, define `CLORO_LIVE_CONTROL_URL=http://127.0.0.1:8082` y `CLORO_DEMO_PASSWORD` antes de ejecutar `.\gradlew.bat :app:testDebugUnitTest --rerun`. Los resultados obtenidos están en el [informe final](INFORME_FINAL.md).

Para generar una llave académica nueva, elige una ruta privada fuera del repositorio y deja que `keytool` solicite ambas contraseñas:

```powershell
keytool -genkeypair -alias cloro-academic -keyalg RSA -keysize 3072 -validity 3650 -storetype JKS -keystore C:\ruta-privada\CloroApp-academica.jks
$env:CLORO_KEYSTORE = 'C:\ruta-privada\CloroApp-academica.jks'
$env:CLORO_STORE_PASSWORD = Read-Host 'Contraseña del JKS' -MaskInput
$env:CLORO_KEY_PASSWORD = Read-Host 'Contraseña de la llave' -MaskInput
.\scripts\CloroApp.ps1 -Accion Firma -HttpAcademico
```

El script ejecuta `apksigner verify --verbose --print-certs` y copia el APK a `build/entrega` o a `-Destino`. Entrega el APK firmado y el JKS por el canal privado indicado por el docente. Comunica las contraseñas por separado. Conserva la misma llave para futuras actualizaciones del APK.

## Alcance y limitaciones

- El backend Python sigue disponible como referencia histórica. No es el servidor de la versión conectada 2.2. La importación de bases SQLite antiguas requiere un procedimiento específico.
- La cola offline funciona con una sesión iniciada. El primer login o el login posterior a un cierre de sesión requiere conexión. Los tokens de Identidad caducan a las ocho horas o con el reinicio del servicio.
- La sincronización es periódica con la aplicación visible. Las notificaciones corresponden a alertas observadas por la app. Las fotos se comparten por acción explícita y se asocian al punto.
- Los escenarios escolares y los resultados de ejecución se documentan en [la matriz](MATRIZ_RUBRICA.md), [el informe](INFORME_FINAL.md) y [la guía de defensa](docs/defensa/GUIA_DEFENSA.md). La planificación para Trello está en [docs/TRELLO.md](docs/TRELLO.md).

## APK firmado y llave JKS

- APK firmado: `CloroApp-2.2.apk`, en la raíz del repositorio.
- Llave de firma: `CloroApp-academica.jks`, en la raíz del repositorio. Alias `cloro-academic`.
- Se generó con `keytool` y se firmó con `.\scripts\CloroApp.ps1 -Accion Firma -HttpAcademico`. La firma se verificó con `apksigner verify`.
- Las contraseñas se entregan por separado al docente.

## Endpoints

- Propios (Identidad y Control): listado, permisos y ejemplos en [docs/API.md](docs/API.md).
- Externo: Open-Meteo, para el clima de la ubicación capturada.

## Evidencia de trabajo colaborativo

- Commits por persona: pestaña Commits y pestaña Insights, sección Contributors, de este repositorio.
- Planificación de tareas: [docs/TRELLO.md](docs/TRELLO.md).
