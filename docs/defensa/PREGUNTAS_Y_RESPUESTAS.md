# Preguntas y respuestas

| Pregunta | Respuesta |
|---|---|
| ¿Para qué sirve MVVM aquí? | Compose muestra estados y recoge eventos. El ViewModel combina reglas, datos y estados. El repositorio encapsula transporte, cola y almacenamiento. |
| ¿Por qué separar Identidad y Control? | Identidad valida credenciales y sesiones. Control aplica las operaciones del dominio y sus transacciones. |
| ¿Cómo se autoriza a un operario? | Control consulta el token en Identidad y comprueba el rol y el ID de la granja de cada punto. |
| ¿Qué ocurre en 3 y 5 ppm? | Ambos límites pertenecen al rango normal. Los límites críticos 2 y 6 pertenecen a advertencia. |
| ¿Qué ocurre si llega la misma solicitud dos veces? | El ID, autor y huella del evento se verifican. El mismo evento se confirma como duplicado. |
| ¿Qué valida el cierre? | Supervisor, alerta abierta, acción y lectura normal reciente tomada después de la acción. |
| ¿Qué significa eliminar un punto? | `DELETE` cambia `active` a falso. El historial se mantiene consultable. |
| ¿Por qué la foto no viaja en el snapshot? | Se consulta por separado como JPEG y se sube con multipart. |
| ¿Qué pasa si Open-Meteo falla? | Aparece un error en el componente ambiental. El formulario de cloro sigue operativo. |
| ¿Qué incluye la ubicación? | Latitud, longitud, precisión y sello temporal. El permiso se solicita al pulsar el botón. |
| ¿Qué mide JaCoCo? | La ejecución del bytecode por las pruebas configuradas. El informe indica líneas y ramas que todavía quedan sin recorrer. |
| ¿Cómo verificas el APK? | Ejecuta apksigner con verify, verbose y print-certs. Identifica el certificado y las versiones del esquema reportadas. |
