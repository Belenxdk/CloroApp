# Preparar el laboratorio

1. Abre la raíz de `eduCloroApp-eft` y sigue los [comandos del README](../../README.md). Confirma JDK 21, Android SDK 36 y los dos puertos libres.
2. Con la misma consola, perfil demo y credenciales de la base de práctica, ejecuta `.\scripts\CloroApp.ps1 Iniciar`. Abre ambos Swagger y usa `python scripts/verificar_api.py --accounts` en la base de prueba.
3. Activa los servicios en Configurar conexión. En el emulador usa `http://10.0.2.2:8082`. En teléfono habilitado ejecuta `adb reverse tcp:8082 tcp:8082` y usa `http://127.0.0.1:8082`.
4. Ensaya registro, aprobación, perfil y recuperación. Prepara una cuenta operativa de F1 y un supervisor. Para el código de recuperación utiliza dos sesiones distintas.
5. Recorre alta de punto, lectura, alerta, acción, lectura normal, cierre y reporte. Pulsa Actualizar antes de cambiar de cuenta. Prueba también el modo avión después de iniciar sesión.
6. Ejecuta una prueba individual, revisa la cobertura y explica la firma del APK. Termina con `.\scripts\CloroApp.ps1 Detener`.
7. Ensaya sin material de apoyo. Revisa la fecha de cierre oficial de AVA antes de considerar publicar cambios.
