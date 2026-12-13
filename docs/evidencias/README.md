> **Archivo histórico de evaluaciones previas.** Para la EFT DSY1105 consulta la matriz vigente y la verificación técnica en la documentación del proyecto. Los resultados y comandos originales de este archivo pertenecen a otra revisión.

# Evidencias de ejecución

- `api-h2.txt` y `api-mysql.txt` registran las solicitudes y respuestas HTTP del flujo completo. Los puntos de prueba y las mediciones se crearon durante cada ejecución.
- `api-h2-reinicio.txt` y `api-mysql-reinicio.txt` corresponden a una consulta posterior a reiniciar Control. El script verifica lecturas, alerta cerrada y evidencia antes de terminar.
- `open-meteo.json` conserva una respuesta real del servicio externo a coordenadas de referencia para QA. Estas coordenadas se usaron para verificar el contrato HTTP.
- `powershell-verificar.txt` y `powershell-ciclo.txt` registran la verificación por PowerShell 7.5.4. El segundo incluye inicio de servicios, comprobación de OpenAPI y generación de la entrega firmada.
- `compilacion.txt` reúne los estados de las compilaciones y el recuento JUnit de Spring Boot. `apk-firma.txt`, `apk-metadatos.txt` y `apk-sha256.txt` identifican la release firmada.
- `adb.txt` registra el intento de instalación y la comprobación de aceleración del emulador.
- El informe JaCoCo completo se genera en `app/build/reports/coverage/test/debug/`. El resumen conserva el total y el alcance exacto de las métricas.
