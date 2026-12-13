# CloroApp 2.2 · EFT DSY1105

**Duoc UC · Equipo 5 · Eduardo Aguirre Flores y Belén Conalef**

CloroApp registra cloro libre en puntos de agua de granjas. El equipo de terreno puede documentar una desviación con coordenadas y fotos, registrar una acción correctiva y comprobar si el agua volvió al rango esperado. La supervisión conserva el historial y valida el cierre. Los umbrales 2, 3, 5 y 6 ppm son datos de práctica del caso académico.

## Ejecutar en Windows

Abre PowerShell en la raíz de la rama `eduCloroApp-eft`. Requiere JDK 21, Android Studio con SDK 36, Build Tools 36.0.0 y Platform Tools, Python 3.10+, Git y Maven 3.9. El script busca Maven en PATH y en la caché local del wrapper. Gradle 9.4.1 se ejecuta con `gradlew.bat`. La primera compilación puede descargar dependencias.

Con una base **nueva** elige dos contraseñas distintas de 10 caracteres o más, hasta 72 bytes UTF-8. Conserva las elegidas para volver a entrar. Un reinicio conserva las cuentas de la base y sus claves. Ejecuta los comandos desde la misma consola.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:CLORO_DEMO_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Clave de los tres perfiles de terreno' -AsSecureString)).Password
$env:CLORO_ADMIN_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host 'Clave distinta para administración' -AsSecureString)).Password
$env:CLORO_SEED = 'true'
$env:SPRING_PROFILES_ACTIVE = 'demo'
.\scripts\CloroApp.ps1 Requisitos
.\scripts\CloroApp.ps1 Bases
.\scripts\CloroApp.ps1 Iniciar
python scripts/verificar_api.py --accounts
```

`Requisitos` se ejecuta antes de iniciar los servicios. Si faltan herramientas y ya existe `sdkmanager`, usa `.\scripts\CloroApp.ps1 Configurar`. Si los puertos están ocupados, define `$env:CLORO_IDENTITY_PORT='18081'` y `$env:CLORO_CONTROL_PORT='18082'` antes de ejecutar los comandos. Ajusta también la URL en Android y ADB. Los procesos escuchan en loopback. Los registros y copias ejecutables están en `build/servicios/`. Para terminar usa `.\scripts\CloroApp.ps1 Detener`.

| Servicio | Dirección predeterminada | Rutas |
|---|---|---|
| Identity | [Swagger 8081](http://127.0.0.1:8081/swagger-ui/index.html) | `/login`, `/session`, `/register`, `/users`, `/users/{id}`, `/profile`, `/password`, `/recovery`, `/users/{id}/recovery` y `/recovery/reset` |
| Control | [Swagger 8082](http://127.0.0.1:8082/swagger-ui/index.html) | Reenvía cuentas a Identity. Expone `/config`, `/snapshot`, `/events`, `/simulate`, `/points`, `/points/{id}` y evidencias de cada punto |
| Open-Meteo | [Forecast](https://open-meteo.com/en/docs) | `GET https://api.open-meteo.com/v1/forecast` con latitud, longitud, hora local y cuatro variables meteorológicas |

Los dos servicios ofrecen `/v3/api-docs`. Consulta [contratos, respuestas y permisos](docs/API.md). Si Maven está en PATH puedes compilar por separado con `mvn.cmd -B -f backend/identity/pom.xml verify` y `mvn.cmd -B -f backend/control/pom.xml verify`.

### Aplicación y acceso

Abre esta raíz en Android Studio con Gradle JDK 21, ejecuta `app` o instala el APK firmado. Selecciona **Configurar conexión**, desactiva **Usar demostración local**, introduce la URL de Control y guarda. En el emulador usa `http://10.0.2.2:8082`. Para USB con depuración autorizada usa `http://127.0.0.1:8082` después de ejecutar lo siguiente.

```powershell
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
& $adb devices
& $adb reverse tcp:8082 tcp:8082
```

| Rol conectado | Cuenta inicial | Privilegios |
|---|---|---|
| Operario | `operario1@cloro.demo` | Registrar mediciones, acciones y fotos en F1 |
| Supervisor | `supervisor1@cloro.demo` | Además administra puntos, corrige, reconoce y cierra alertas de F1 |
| Jefatura | `jefatura1@cloro.demo` | Consultar las tres granjas y exportar CSV sin permiso de escritura |
| Administrador | `admin1@cloro.demo` | Aprobar o suspender cuentas, asignar uno de los otros tres roles y granjas F1–F3, gestionar recuperaciones de laboratorio |

El simulador local trae 15 identidades ficticias de tres perfiles y muestra la clave de ejemplo en **Ver cuentas de demostración**. El cuarto rol y las operaciones de cuenta requieren Identity. Los usuarios locales comparten el escenario ficticio. El almacenamiento conectado se separa por servidor y usuario.

1. En el acceso conectado, **Crear cuenta** registra una solicitud pendiente. La cuenta empieza sin granjas. El dominio `cloro.demo` se reserva a las semillas. El administrador selecciona **Editar asignación**, elige rol y granjas y pulsa **Aprobar y activar**.
2. Desde **Menú → Mi perfil** cambia el nombre o la contraseña. Las granjas, el rol y el correo quedan en consulta. Cambiar la contraseña o la asignación invalida sesiones previas.
3. **Olvidé mi contraseña** registra una solicitud de 15 minutos. En otra sesión, el administrador actualiza **Usuarios**, verifica la identidad presencialmente y genera un código de un uso válido por 10 minutos. El solicitante usa **Ya tengo un código**, su correo y una nueva contraseña confirmada. Solo funciona en perfil `demo`, sin `prod` ni `production`. No hay correo saliente ni autorrecuperación de administrador. Sin ese perfil el servicio responde 503.
4. En **Puntos → Control** guarda una lectura de 1,4. Añade ubicación si corresponde y consulta el clima opcional. En **Seguimiento** captura y envía una foto y registra una acción. Guarda después una lectura de 4,0. Usa **Actualizar** antes de salir. El supervisor podrá cerrar con una acción y una lectura normal posterior vigente. Una corrección genera otra fila vinculada a la original.
5. Activa notificaciones en **Ajustes**. Son locales y se producen al detectar alertas nuevas o cambios durante el uso de la app. Al pulsarlas se abre Alertas tras iniciar sesión. El sistema puede denegar permisos. Los puntos archivados se consultan con **Incluir puntos archivados**.

### Persistencia y arquitectura

- Compose presenta los estados de `CloroViewModel`. `Fields` aplica reglas de dominio. `CloroRepository` maneja snapshots y cola. `AccountRepository` gestiona cuentas. Retrofit usa OkHttp con Bearer para Control y otro cliente sin credenciales para Open-Meteo. [Diagramas](docs/DIAGRAMAS.md).
- `SharedPreferences` guarda el snapshot y el evento en una misma escritura. Al reconectar, **Actualizar** o la consulta periódica en primer plano envía la cola en orden. Solo se retiran eventos confirmados. Un conflicto conserva el evento y puede bloquear los siguientes hasta que se resuelva. El acceso conectado tras cerrar la app requiere red. Un reinicio de Identity o el límite de ocho horas invalida la sesión.
- La cámara delega la captura mediante FileProvider. El JPEG comprimido se guarda en almacenamiento privado. La subida por punto es manual. La ubicación incluye precisión y fecha. El clima muestra temperatura, humedad, precipitación y condición. Su fallo permite continuar.
- Spring Boot 3.5.8 usa Flyway y validación JPA. Identity conserva cuentas, BCrypt y huellas de recuperación. Control conserva granjas, galpones, puntos, registros, eventos y evidencias. H2 usa `data/identity.mv.db` y `data/control.mv.db`. El servidor Python se conserva como referencia histórica.
- Para MySQL 8.4, configura `CLORO_IDENTITY_DB_PASSWORD` y `CLORO_CONTROL_DB_PASSWORD` con valores distintos. Con Docker Compose v2 ejecuta `Bases`, `Iniciar` y `Detener` con `-Base MySQL`. Los puertos de las bases son 3307 y 3308. En ejecución manual cada servicio acepta `DB_URL`, `DB_USER` y `DB_PASSWORD`.

## Verificación y entrega

```powershell
$env:CLORO_LIVE_CONTROL_URL = 'http://127.0.0.1:8082'
$env:CLORO_LIVE_WEATHER = 'true'
.\scripts\CloroApp.ps1 Pruebas
.\scripts\CloroApp.ps1 Cobertura
python scripts/resumir_cobertura.py
.\gradlew.bat :app:connectedDebugAndroidTest
.\scripts\CloroApp.ps1 Firma -ClaveLocal -HttpAcademico
```

Las pruebas activas agregan datos. Usa bases de laboratorio. Para forzar la repetición tras cambiar variables ejecuta `.\gradlew.bat :app:createDebugUnitTestCoverageReport --rerun-tasks`. La prueba instrumentada requiere un emulador o teléfono de pruebas sin otra instalación con firma incompatible.

Última verificación local con servicios activos y acceso a Internet. **39 pruebas JVM Android, 5 instrumentadas y 10 de backend aprobadas**. JaCoCo midió **93,15 %** de líneas y **74,63 %** de ramas de lógica y adaptadores. Android completo alcanzó 39,46 % de líneas. Los informes están en `app/build/reports/coverage/test/debug/index.html` y `report.xml`. Revisa el [detalle de verificación](docs/VERIFICACION.md).

La versión 2.2 usa `versionCode=5`, SDK mínimo 24 y objetivo 36. El APK académico queda en `build/entrega/CloroApp-2.2-academica.apk`. `-ClaveLocal` crea o reutiliza `%LOCALAPPDATA%\CloroApp\DSY1105\equipo5.jks` y protege la credencial con DPAPI del usuario de Windows. La llave privada queda fuera de Git. [Configuración, firma y verificación](docs/defensa/APK_FIRMADO_EXPLICADO.md). Para HTTPS omite `-HttpAcademico` y configura una URL HTTPS. La demostración por HTTP debe limitarse al entorno de laboratorio.

**Antes de entregar**, revisen el [cumplimiento del encargo](MATRIZ_RUBRICA.md), [aportes reales](docs/defensa/APORTES_REALES.md), [planificación propuesta](docs/TRELLO.md) y [práctica individual](docs/defensa/GUIA_DEFENSA.md). Verifiquen el plazo oficial antes de publicar. En AVA debe constar la entrega grupal y cada estudiante debe completar su formulario individual con nombre completo, equipo 5 y CloroApp. Coordinen APK y JKS académico por los canales autorizados del docente.
