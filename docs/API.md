# API y persistencia

| Sistema | Puerto | Configuración |
|---|---:|---|
| Identidad | 8081 | `SERVER_PORT`, `SERVER_ADDRESS`, `CLORO_DEMO_PASSWORD` |
| Control | 8082 | `SERVER_PORT`, `SERVER_ADDRESS`, `IDENTITY_URL`, `CLORO_SEED`, `CLORO_RULES_FILE` |
| MySQL Identidad | 3307 | `CLORO_IDENTITY_DB_PASSWORD` |
| MySQL Control | 3308 | `CLORO_CONTROL_DB_PASSWORD` |

Ambos procesos aceptan `DB_URL`, `DB_USER` y `DB_PASSWORD`. Por defecto escuchan en 127.0.0.1. Swagger está en `/swagger-ui/index.html` y OpenAPI en `/v3/api-docs` en ambos puertos. Los endpoints protegidos reciben `Authorization: Bearer <token>`. Los errores del dominio responden `{"error":"mensaje"}`.

| Servicio | Método y ruta | Cuerpo o parámetros | Respuesta correcta | Permisos |
|---|---|---|---|---|
| Ambos | POST /login | JSON con `email`, `password` | 200 con `token` y `user` | Pública |
| Ambos | POST /register | `name`, `email`, `password`, `confirmation` | 201 pendiente, 409 duplicado | Pública, sin rol ni granjas |
| Ambos | GET /users | Bearer | 200, cuentas sin hashes y sin administradores | Administrador |
| Ambos | PUT /users/{id} | `role`, `farms`, `enabled` | 204 e invalida sesiones | Administrador, roles asignables Operario, Supervisor o Jefatura |
| Ambos | PUT /profile | `name` | 200, perfil vigente | Cuenta propia |
| Ambos | PUT /password | `current`, `password`, `confirmation` | 204 e invalida sesiones | Cuenta propia |
| Ambos | POST /recovery | `email` | 202 genérico, solicitud de 15 minutos | Pública en demo |
| Ambos | POST /users/{id}/recovery | Bearer | 200, `token` visible solo en esa respuesta | Administrador en demo |
| Ambos | POST /recovery/reset | `email`, `token`, `password`, `confirmation` | 204 e invalida sesiones | Código de 10 minutos en demo |
| Ambos | GET /session | Bearer | 200 con id, nombre, email, roles y granjas | Sesión |
| Ambos | DELETE /session | Bearer | 204 | Sesión |
| Control | GET /config | Bearer | 200 con cuatro umbrales, excepciones y vigencia | Sesión |
| Control | GET /snapshot | Bearer | 200 con puntos, mediciones, alertas, acciones y fecha | Granjas asignadas |
| Control | GET /points | Bearer | 200 con puntos activos y archivados | Granjas asignadas |
| Control | GET /points/{id} | ID del punto | 200 con el punto | Granja asignada |
| Control | POST /points | JSON `barnId`, `name`, `location`, `type` | 201 con punto e ID | Supervisor, granja asignada |
| Control | PUT /points/{id} | Mismo JSON. Galpón en la misma granja | 200 con punto actualizado | Supervisor, granja asignada |
| Control | DELETE /points/{id} | ID del punto | 204. Marca el punto archivado | Supervisor, granja asignada |
| Control | POST /events | JSON con ID, tipo y un registro en payload | 200 con aceptación y duplicado | Según tipo |
| Control | POST /simulate | Sin cuerpo | 200 con `generated: true`. Ronda etiquetada Simulador | Supervisor, granjas asignadas |
| Control | GET /points/{point}/evidence | ID del punto | 200, hasta 100 metadatos | Operario o Supervisor, granja asignada |
| Control | GET /points/{point}/evidence/{id} | ID del punto y de la foto | 200, JPEG | Operario o Supervisor, granja asignada |
| Control | PUT /points/{point}/evidence/{id} | Multipart con `capturedAt` e `image` (JPEG hasta 2.000.000 bytes) | 204, idempotente para el mismo autor y contenido | Operario o Supervisor, granja asignada |

Códigos adicionales. 400 para entradas inválidas y reglas incumplidas. 401 para credenciales o sesión inválida. 403 para rol o granja prohibidos. 404 para recurso inexistente. 409 para identificadores en conflicto. 413 para cargas mayores al límite multipart. 503 cuando Control no puede consultar Identidad.

```json
{
  "id": "evento-1",
  "type": "reading",
  "payload": {
    "readings": [
      {"id":"lectura-1","point":"P01","value":1.4,"time":1795968000000,"extras":"Observación"}
    ]
  }
}
```

Usa marcas de tiempo actuales en milisegundos Unix. `coordinates` es opcional y contiene `latitude`, `longitude`, `accuracy` en metros y `capturedAt`. Para corregir, un supervisor envía otra lectura con `replaces` y `reason`. Para una acción el tipo es `action` y el elemento de `actions` lleva `id`, `point`, `incident`, `text`, `time`. Para reconocer o cerrar el tipo es `incident` y el elemento de `incidents` lleva `id`, `point`, `closed`. El servidor deriva autor, clasificación, motivos de alerta, estado y sello de cierre.

La fila del punto se bloquea al sincronizar eventos, editar o archivar. El identificador de evento y su huella se guardan en la misma transacción que la medición y la alerta. Reenviar la misma solicitud con la misma cuenta devuelve `duplicate: true`. El snapshot incluye los registros de los puntos archivados.

Identity añade `backend/identity/src/main/java/db/migration/V2__AccountAccess.java` para sustituir el CHECK anónimo de V1 y habilitar las cuentas previas. V3 añade plazos y huella SHA-256 del código aleatorio de 128 bits. Un bloqueo de fila protege su consumo único. Control reenvía las rutas de cuenta a Identity por `IDENTITY_URL`. `SERVER_PORT` prevalece sobre `CLORO_IDENTITY_PORT` y `CLORO_CONTROL_PORT` en cada proceso.

Las migraciones SQL están bajo `backend/*/src/main/resources/db/migration`. La autorización de granja usa los IDs de la sesión de Identidad. Las cuentas tienen un único rol validado mediante restricción SQL. Las granjas, galpones y puntos son tablas de Control. La tabla `records` guarda tipo y relación al padre como columnas y el cuerpo específico del contrato en JSON. Las coordenadas aparecen en el cuerpo de la lectura. Las fotos se guardan en `evidence` con una referencia al punto y JPEG binario.

[Open-Meteo Forecast API](https://open-meteo.com/en/docs) es una API externa HTTPS. Android solicita `temperature_2m`, `relative_humidity_2m`, `precipitation` y `weather_code` en `current` y muestra la hora local devuelta.
