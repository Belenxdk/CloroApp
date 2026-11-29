# Ejercicios de modificación en vivo

Practica con una rama y una base aisladas. Al cambiar el esquema agrega una migración nueva. Vuelve a la base de estudio entre ejercicios para que los resultados sean comparables.

| Nº | Cambio | Archivos y funciones | Pasos y resultado esperado | Verificación |
|---:|---|---|---|---|
| 1 | Agregar etiqueta a un punto | `Store.java:Point`, Flyway, `ControlService.PointInput/PointView`, `Models.kt:Point/Codec`, `PointAdministration` | Agrega columna nullable, expón el campo y enlázalo al formulario. El punto conserva su etiqueta tras actualizar. | Crea un punto, reinicia Control y consulta el ID. |
| 2 | Agregar fecha de inspección | `Store.java:Point`, Flyway, `ControlService.savePoint`, `CloroRepository.savePoint` | Persiste fecha ISO opcional. Valídala y conserva puntos anteriores. | Un PUT válido devuelve la fecha y un texto inviable devuelve 400. |
| 3 | Cambiar longitud del nombre | `ControlService.PointInput`, `PointAdministration` | Reduce el máximo a 80 y muestra el límite al editar. | Envía 81 caracteres y comprueba HTTP 400. |
| 4 | Limitar observaciones | `CloroViewModel.saveReading`, `ControlService.reading` | Valida 250 caracteres antes de encolar y en servidor. | Prueba 250 y 251 en los dos niveles. |
| 5 | Ajustar un borde de clasificación | `Models.kt:CompanyConfig.level`, `Rules.Range.level`, `ConfigTest`, `RulesTest` | Cambia temporalmente el límite superior normal a exclusivo y actualiza ambas pruebas. | El valor 5 se clasifica como advertencia en Android y Control. |
| 6 | Crear endpoint de granjas | `ControlController`, `ControlService`, `Store.java:Farms` | Agrega GET /farms y filtra por `profile.farms()`. | Operario 1 ve F1 y Jefatura ve F1, F2 y F3. |
| 7 | Exponer galpones | `ControlController`, `ControlService`, `Store.java:Barns` | Crea GET /farms/{id}/barns y reutiliza `requireFarm`. | Consulta F1 y luego intenta F2 con Operario 1. |
| 8 | Filtrar puntos activos | `ControlController.points`, `ControlService.list` | Recibe active como parámetro opcional. Conserva listado completo para snapshot. | Archiva un punto y comprueba que no salga con active=true. |
| 9 | Filtrar lecturas por fecha | `Store.java:Entries`, `ControlService.snapshot` | Agrega consulta entre dos marcas de tiempo y un endpoint de consulta para un punto. | Confirma los límites con lecturas anterior, dentro y posterior. |
| 10 | Reducir DTO de respuesta | `ControlService.PointView`, `Models.kt:Codec` | Agrega DTO abreviado para listado, preserva el contrato completo de snapshot. | Compara listado y detalle en Swagger. |
| 11 | Controlar error de punto archivado | `ControlService.reading`, `Errors`, `Services.kt:failure` | Responde 409 al intentar medir un punto archivado y muestra el mensaje remoto. | Archiva, intenta guardar y ejecuta la prueba de conflicto. |
| 12 | Verificar revocación | `backend/identity/.../IdentityTest.java` | Ejecuta dos consultas después de logout y agrega una aserción de 401. | Ejecuta `mvn -f backend/pom.xml -pl identity test`. |
| 13 | Probar ubicación incompleta | `CoordinatesTest`, `Models.kt:Codec` | Añade una lectura JSON sin accuracy. El snapshot se carga con coordenadas nulas. | Ejecuta `--tests '*CoordinatesTest'`. |
| 14 | Cambiar regla de cierre | `ControlService.incident`, `CloroViewModel.updateIncident` | Exige reconocimiento previo y añade prueba de cierre directo. | Flujo de cierre directo falla y reconocer → cerrar funciona. |
| 15 | Añadir filtro en Histórico | `AppScreens.kt:Detail` | Agrega un chip Solo correcciones y aplica el filtro antes de la lista. | Crea una lectura y una corrección. Solo aparece la segunda. |
| 16 | Mostrar ID del dato original | `AppScreens.kt:Detail`, `CloroViewModel.latest` | Añade el ID que se corregirá en el formulario al activar Corrección. | Compara el ID visible con `replaces` en el snapshot. |
| 17 | Exportar precisión GPS | `CloroViewModel.csv` | Agrega columna opcional `precision_m` y rellénala con `coordinates.accuracy`. | Exporta una lectura con ubicación y otra sin ella. |
| 18 | Ampliar respuesta ambiental | `Services.kt:WeatherApi/CurrentWeather`, `MeasurementLocation` | Solicita `wind_speed_10m`, parsea un campo nullable y muéstralo cuando exista. | MockWebServer valida el query y una respuesta sin viento. |
| 19 | Usar un endpoint CRUD desde Retrofit | `Services.kt:ControlApi`, `CloroRepository`, `PointAdministration` | Conecta GET /farms/{id}/barns del ejercicio 7. Selecciona un galpón desde esa respuesta. | MockWebServer verifica ruta y el formulario guarda el ID elegido. |
| 20 | Añadir estado de envío de fotos | `PhotoEvidence.kt`, `CloroRepository.uploadEvidence` | Expón estado por ID durante la subida y conserva el archivo si el servidor falla. | Simula 503, verifica mensaje y reintenta con 204. |
| 21 | Probar acceso a otra granja | `ControlTest.archivesPointButPreservesHistoryAndChecksFarm` | Agrega intento de POST con un galpón de F2 desde un supervisor de F1. | La prueba espera HTTP 403 y snapshot sin cambios. |
| 22 | Cambiar vigencia de lectura | `Rules`, `CloroViewModel.loadRules/stale`, `CLORO_RULES_FILE` | Configura 10 minutos y reinicia Control. La app recarga reglas al sincronizar. | Una lectura de 11 minutos aparece vencida y no habilita cierre. |
