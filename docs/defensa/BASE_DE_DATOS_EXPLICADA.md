# Base de datos

Identidad guarda las cuentas y asociaciones de rol y granja en `accounts`. BCrypt se almacena en `password_hash`. Los IDs de granja referencian el dominio Control mediante el contrato de la sesión.

Control almacena granjas, galpones y puntos en tablas relacionadas por claves foráneas. `records` relaciona cada lectura, alerta o acción con el punto y con el registro del que depende. `events` mantiene la idempotencia. `evidence` mantiene fotos JPEG con autor, fecha y punto. Flyway aplica SQL versionado. Hibernate valida que el esquema coincida con las entidades.

Los tests usan H2 en memoria. El laboratorio puede usar H2 en archivo o MySQL. Para comprobar persistencia crea registros, reinicia Control y ejecuta `verificar_api.py --recheck ID`. Para agregar una columna, crea una migración nueva y deja las aplicadas con el mismo checksum.

[Diagrama entidad-relación](../DIAGRAMAS.md)
