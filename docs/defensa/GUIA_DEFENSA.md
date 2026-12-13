# Defensa individual de CloroApp · Equipo 5

La defensa representa el 80 % de la EFT y dura un máximo de 15 minutos. Esta guía sirve para estudiar y ensayar de antemano. Durante la evaluación sigue las reglas del docente y demuestra el trabajo sin asistencia prohibida. Explica la procedencia del código y limita las atribuciones a lo que puedas acreditar.

## Recorrido que conviene dominar

Prepara dos sesiones de laboratorio, una operativa y otra de supervisión. Mide 1,4 en un punto activo, registra una acción de cinco caracteres o más y toma otra lectura de 4,0. Sincroniza, cambia al supervisor y cierra la alerta dentro de la vigencia. Si el primer paso falla, identifica la capa afectada y muéstrala. En la pauta, una falla de ejecución puede dejar sin evaluar lo que sigue.

En Android, la raíz de los archivos es `app/src/main/java/com/example/cloroapp/`. En cada servicio es `backend/{identity,control}/src/main/java/com/cloroapp/`.

- **Kotlin y Compose**. En `ui/screens/AppScreens.kt` observa `Detail`. Un valor local recordado conserva el borrador. El botón envía un evento. Una variación en el estado observado recompone la parte afectada. Las contraseñas del editor usan `remember` y se descartan al salir. Explica qué se pierde al matar el proceso y qué se recupera desde almacenamiento.
- **MVVM**. `viewmodel/CloroViewModel.kt` valida en `saveReading` y coordina `commit` y `sync`. Los setters privados impiden que la pantalla reemplace el snapshot. `viewModelScope` limita la vida de la corrutina y `withContext(io)` desplaza operaciones de entrada y salida. `operation` evita duplicaciones mientras hay trabajo y propaga la cancelación.
- **POO**. `model/Validation.kt` declara la interfaz `FieldRule`. `TextRule` encapsula límites y fija el orden de validación. Una subclase sobrescribe `checkFormat` para la clave y otras lo hacen para cloro y correo. `AccountForm.errors` recibe reglas por la interfaz y las ejecuta sin conocer la implementación. Predice el comportamiento de una contraseña de 37 letras acentuadas con el máximo BCrypt de 72 bytes.
- **Persistencia**. En `repository/CloroRepository.kt` sigue `key`, `commit`, `load`, `pending` y `flush`. `Codec` transforma objetos en JSON y al revés. La edición de preferencias incluye lectura y evento. Tras un corte, la cola reintenta conservando el identificador. Control compara propietario y huella. Si el identificador ya existe con otro contenido, responde 409.
- **REST y Spring**. `network/Services.kt` declara rutas y el interceptor. `ControlController.events` recibe el lote, `Client.profile` valida contra Identity y `ControlService.apply` bloquea el punto y elige la operación. `Store.java` agrupa entidades y repositorios JPA. `Entry.parent` enlaza una acción a su alerta y una corrección a la lectura anterior. La transacción cubre el registro y el recibo del evento.
- **Identidad**. `Directory.register` asigna Operario pendiente, sin granjas. `Directory.assign` exige Administrador y concede acceso por granja. `IdentityService.profile` compara la versión de sesión con la cuenta actual. `Recovery.reset` usa bloqueo de fila y revoca accesos. Explica por qué el código de laboratorio se entrega después de verificar a la persona y qué falta para una operación fuera del laboratorio.
- **Errores y permisos**. Compara 400, 401, 403, 409 y 503. `Errors.java` traduce excepciones de negocio, `ServiceFailure` conserva el estado HTTP. Un corte de red deja datos pendientes. El permiso de ubicación denegado debe dejar utilizable el botón Guardar. Un fallo de Open-Meteo afecta solo al clima.
- **Recursos nativos**. `PhotoEvidence.kt` crea un temporal y comparte una URI de FileProvider. Al cancelar elimina el temporal. Al confirmar corrige orientación, escala, comprime y guarda en la zona privada. `DeviceLocation.kt` combina proveedores según permisos, precisión y antigüedad. `AlertNotifier.kt` usa el canal `cloro_alerts` y el ID del incidente para reemplazar una notificación. `MainActivity.kt` atiende el intent. Las alertas dependen de la app en uso.
- **Pruebas y distribución**. Distingue un test JUnit de límites, un servidor simulado de MockWebServer, MockMvc con H2, una prueba HTTP entre procesos y una instrumentada con Android real en emulador. En JaCoCo identifica numerador, denominador, líneas y ramas. En el APK compara SHA-256 del binario y del certificado, luego explica qué comprueba zipalign.

## Trece comprobaciones de ensayo

El PDF del encargo describe condiciones generales de defensa sin los trece descriptores individuales ni sus ponderaciones. Las siguientes comprobaciones derivan de los temas del proyecto. **Los trece desempeños personales quedan sin evaluar** hasta observar el ensayo y contrastarlo con el instrumento individual oficial.

| Nº | Eduardo debe demostrar sin ayuda | Evidencia disponible para practicar |
|---:|---|---|
| 1 | Iniciar el proyecto, detectar un puerto ocupado y corregir la URL | `scripts/CloroApp.ps1` y Swagger |
| 2 | Explicar Kotlin, composición, ciclo de vida y navegación | `MainActivity.kt` y `navigation/Routes.kt` |
| 3 | Seguir una interacción a través de MVVM | `Detail → saveReading → commit` |
| 4 | Extender una regla con herencia y polimorfismo | `TextRule` y `ValidationTest` |
| 5 | Agregar una pantalla y validar un formulario por campo | `AccountScreens.kt` y `AccountForm.errors` |
| 6 | Recuperar datos locales y razonar sobre duplicados | `RepositoryTest` y la cola en SharedPreferences |
| 7 | Modificar una entidad o tabla conservando datos | `Store.java` y `MigrationTest` |
| 8 | Exponer un endpoint, validarlo y autorizarlo | `ControlController`, `ControlService` y `Client.Profile` |
| 9 | Consumir ese contrato y explicar fallos | `ControlApi`, `AccountRepository` y `userMessage` |
| 10 | Mostrar cámara, ubicación, notificaciones y denegación de permisos | `FieldTest`, `DeviceLocationTest` y un emulador |
| 11 | Integrar Open-Meteo y probar una respuesta incompleta | `WeatherRepository` y `NetworkTest` |
| 12 | Ejecutar una prueba funcional, cambiar una regla y leer cobertura | `verificar_api.py`, `RulesTest` y JaCoCo |
| 13 | Verificar distribución y justificar aportes personales reales | `apksigner`, `zipalign`, Git y evidencia disponible del equipo |

Para cada fila marca «lo hago sin ayuda», «necesito practicar» o «no comprobado» después del ensayo. Reserva seis minutos para modificar código. Usa el [simulacro cronometrado](SIMULACRO_15_MINUTOS.md), los [ejercicios](MODIFICACIONES_EN_VIVO.md), la [firma](APK_FIRMADO_EXPLICADO.md) y los [aportes](APORTES_REALES.md).
