# Planificación para Trello

Cada fila se puede trasladar como una tarjeta. El estado se refiere al trabajo en la rama local. La asignación se deja vacía hasta que el equipo confirme responsables. El tablero y sus fechas deberán acreditarse con evidencia del equipo.

| Lista | Título | Descripción | Indicador | Aceptación | Dependencias | Responsable |
|---|---|---|---|---|---|---|
| Completado | Auditar y proteger avances | Comparar cinco referencias y partir de appFuncional | 4 / IE 3.3.2 | Rama local y auditoría escritas, remoto intacto | Clon local | |
| Completado | Implementar y probar Spring Boot | Separar identidad y control con persistencia | 4 / IE 3.1.2 | JUnit, HTTP y reinicio con H2 y MySQL registrados | JDK 21 y Maven | |
| En revisión | Integrar Retrofit y CRUD | Conectar formularios Android a Control | 4 / IE 3.1.3 | Crear, editar y archivar desde Android y consultar desde otra sesión | Servicios y dispositivo | |
| En revisión | Integrar Open-Meteo | Consultar clima con coordenadas autorizadas | 4 / IE 3.1.4 | Ver clima y probar caída sin bloquear medición | Ubicación y acceso a Internet | |
| En revisión | Revisar navegación, cámara y GPS | Probar permisos, captura y consulta en un dispositivo | 4 / IE 3.1.1 | Recorrido de los tres perfiles con capturas verificables | Emulador o teléfono | |
| Completado | Aumentar cobertura móvil | Cubrir ViewModel, dominio, repositorios y errores | 4 / IE 3.2.1 | Informe JaCoCo con mínimo 80% en lógica | Gradle, SDK y pruebas | |
| En revisión | Verificar entrega firmada | Generar APK release con llave académica | 4 / IE 3.3.1 | Apksigner y verificación de instalación | SDK y JKS | |
| Pendientes | Adjuntar historial del tablero | Incorporar evidencia real, fechas y responsables confirmados | 4 y 5 / IE 3.3.2 | Actividad trazable de ambos integrantes | Acceso al tablero real | |
| En progreso | Ejecutar simulacro individual | Guía de 15 minutos lista. Falta el ensayo de cada integrante. | 5 / IE 3.1.1–3.2.2 | Cada integrante explica y ejecuta el flujo por su cuenta | Aplicación y servicios disponibles | |
| Backlog | Migrar SQLite existente | Crear un proceso verificable de importación si hay datos históricos reales | 4 / IE 3.1.2 | Comparar recuentos y relaciones antes/después en una copia aislada | Copia autorizada y validación del equipo | |
