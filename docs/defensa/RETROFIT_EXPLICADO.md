# Retrofit en CloroApp

`network/Services.kt` declara `ControlApi` y `WeatherApi`. Una función por ruta indica verbo, parámetros y cuerpo. `controlApi` configura OkHttp, tiempos de espera y un interceptor que adjunta el Bearer al servicio propio. `CloroRepository` interpreta el cuerpo de Control y `Codec` traduce los snapshots para Android. Open-Meteo se consulta por un cliente independiente y Gson deserializa el pronóstico.

Para cambiar el contrato, actualiza el controlador y la interfaz o el JSON correspondiente. Luego actualiza el repositorio y la pantalla que consume el nuevo dato. Agrega una prueba con MockWebServer que compruebe verbo, ruta, cuerpo y resultado de un error. Las operaciones del ViewModel usan corrutinas. La cola elimina un evento tras la confirmación del servidor.

Para estudiar el registro, sigue `AccountScreens.kt → CloroViewModel.submit → AccountRepository.submit → ControlApi.register`. Observa qué campos envía y por qué no incluye roles. `ServiceFailure.status` distingue el 401 que obliga a reautenticar, el 403 por autorización y el 409 por correo duplicado.
