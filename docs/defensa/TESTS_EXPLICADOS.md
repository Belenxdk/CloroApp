# Explicar una prueba

Abre `ConfigTest.exactBoundaries`. La preparación carga el archivo de configuración. La acción calcula la clasificación para cada valor. Las aserciones confirman cómo se comporta en los bordes. Cambia temporalmente la comparación en `CompanyConfig.level`, ejecuta la prueba y explica qué fallo detecta.

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests '*ConfigTest.exactBoundaries'
mvn -f backend/pom.xml -pl control '-Dtest=RulesTest' test
.\gradlew.bat :app:createDebugUnitTestCoverageReport
```

`NetworkTest` levanta un HTTP local y verifica que los errores del servidor sean visibles. `IdentityTest` prueba revocación y acceso al perfil. `ControlTest` usa MockMvc y H2 para probar autorización, conservación histórica, duplicados y cierre. `verificar_api.py` prueba ambos servicios levantados y usa el contrato HTTP real.

Las pruebas de límites evitan alertas incorrectas por comparaciones inclusivas equivocadas. Las pruebas de permisos evitan cambios con un rol inválido o desde otra granja. Las pruebas de duplicación detectan errores que podrían multiplicar una lectura cuando se reintenta la sincronización.

En `FieldTest` se ejecutan Android, permisos, almacenamiento y FileProvider en el emulador. `CloroViewModelTest` usa un reloj controlado y una función de aviso como doble. `LiveControlTest` y `NetworkTest.liveWeatherOverHttps` requieren las variables del [protocolo de verificación](../VERIFICACION.md). Explica qué pruebas se omiten si faltan, dónde quedan HTML y XML y por qué el total de líneas de la aplicación completa difiere del subconjunto de lógica.
