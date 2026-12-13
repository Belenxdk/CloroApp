> **Archivo histórico de evaluaciones previas.** Para la EFT DSY1105 consulta la matriz vigente y la verificación técnica en la documentación del proyecto. Los resultados y comandos originales de este archivo pertenecen a otra revisión.

# Auditoría inicial

Base de trabajo `origin/appFuncional` (`0df414d`). El espacio estaba vacío y se clonó el repositorio. El checkout original `main` estaba limpio. Se creó `evaluaciones-4-5` sin publicar cambios.

| Rama | Referencia | Diferencia frente a la base |
|---|---|---|
| main | ffc2690 | Integra el demo y los modelos. 24 archivos difieren. |
| app-demo-ejemplo | d0c39be | Demo anterior. 19 archivos difieren. |
| edu-feature/datos | acb2adc | Proyecto inicial. 25 archivos difieren. |
| feature/ui | 780760f | Modelo inicial. 26 archivos difieren. |
| appFuncional | 0df414d | Incluye flujos de operación, sincronización y pruebas. |

`appFuncional` y `main` comparten el ancestro `acb2adc`. La rama de trabajo conserva el código de `appFuncional` que ya incorporaba los flujos del demo y conserva las otras ramas como referencias del historial. Los modelos alternativos de `main` no son utilizados por los flujos de `appFuncional`.

La base usa Kotlin, Compose, Gradle 9.4.1, AGP 9.2.1, bytecode Java 11, SDK de compilación 37 y destino 36. El catálogo declara Kotlin Compose 2.2.10. `MainActivity` aloja la navegación y solicita permiso de notificación. El manifiesto habilita Internet y HTTP sin cifrar y deshabilita respaldos. No declara ubicación. El repositorio usa SharedPreferences para configuración, caché y cola, y HttpURLConnection para login, snapshot, configuración, eventos y simulación. El ViewModel concentra validación, alertas, selección por granja y exportación. `PhotoEvidence.kt` usa TakePicturePreview. Python persiste snapshots y eventos idempotentes en SQLite. El árbol incluye ConfigTest, pruebas Python y pruebas de plantilla. No había firma release, JKS, informe de cobertura ni APK versionados.

| Indicador | Línea base |
|---|---|
| 4 / IE 3.1.1 | Pantallas y flujos presentes. Ejecución pendiente de comprobar. |
| 4 / IE 3.1.2 | API Python y SQLite. Falta Spring Boot. |
| 4 / IE 3.1.3 | Eventos y snapshots con HTTP manual. Falta CRUD de puntos. |
| 4 / IE 3.1.4 | Falta API externa. |
| 4 / IE 3.2.1 | Pruebas parciales. Falta cobertura medida. |
| 4 / IE 3.3.1 | Falta firma release. |
| 4 / IE 3.3.2 | Historial Git disponible. Trello sin evidencia adjunta. |
| 5 / IE 3.1.1–3.1.3 | Base existente. Falta demostración integral y práctica guiada. |
| 5 / IE 3.2.1–3.2.2 | Pruebas existentes. Falta medición de cobertura y guía. |
| 5 / IE 3.3.1–3.3.2 | Falta procedimiento reproducido de firma y resumen atribuible. |
