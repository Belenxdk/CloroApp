# Microservicios

Identidad escucha en 8081. `IdentityController.login` recibe un DTO validado. `IdentityService.login` consulta `Accounts`, valida BCrypt y emite un token. `GET /session` devuelve el perfil y `DELETE /session` revoca el token.

Control escucha en 8082. `ControlController` recibe solicitudes de Android. `Client.profile` consulta Identidad y `ControlService` valida rol y granja. `ControlService.apply` sincroniza un evento y confirma su ID tras escribir medición, alerta o acción. `Rules.Range` concentra clasificación y umbrales. `EvidenceController` maneja cargas binarias por punto. Usa `/v3/api-docs` y `/swagger-ui/index.html` para ver ambos contratos.

Practica encontrando una llamada desde `POST /events` hasta `Entry` y explicando el bloqueo del punto. Relaciona 400 con entradas inválidas, 401 con sesión inválida, 403 con permisos y 409 con un identificador reutilizado.

`AccountController` reenvía a Identity las operaciones de cuenta de Android. En Identity, `DirectoryController` delega registro y asignaciones a `Directory`. El administrador tiene una cuenta protegida sin granjas operativas. `RecoveryController` delega la solicitud y el consumo del código a `Recovery`. Contrasta el 403 para Supervisor en `/users` con el 403 del Administrador al operar sobre puntos.
