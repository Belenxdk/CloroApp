# Preparar el laboratorio

1. Usa la rama local `evaluaciones-4-5`, JDK 21 y SDK Android 36. Revisa los requisitos de [README](../../README.md).
2. Define `CLORO_DEMO_PASSWORD` y `CLORO_SEED=true`. Ejecuta `.\scripts\CloroApp.ps1 -Accion Bases` e `Iniciar`.
3. Abre Swagger de Identidad y Control. Ejecuta `.\scripts\CloroApp.ps1 -Accion Verificar`.
4. Inicia Android en el dispositivo. Usa 10.0.2.2:8080 desde emulador, o 127.0.0.1:8080 desde teléfono con adb reverse.
5. Recorre Alta de punto → medición → alerta → acción → lectura normal → cierre → reporte.
6. Ejecuta una prueba individual y genera el informe de cobertura. Revisa la firma del APK.
7. Detén los servicios al terminar. Guarda evidencias de comandos, resultados y cambios en tu entorno local.
