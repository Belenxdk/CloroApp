package com.example.cloroapp.network

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import org.json.JSONObject

interface ControlApi {
    @POST("register") suspend fun register(@Body body: RequestBody): Response<ResponseBody>
    @POST("recovery") suspend fun requestCode(@Body body: RequestBody): Response<ResponseBody>
    @POST("recovery/reset") suspend fun reset(@Body body: RequestBody): Response<ResponseBody>
    @PUT("profile") suspend fun rename(@Body body: RequestBody): Response<ResponseBody>
    @PUT("password") suspend fun password(@Body body: RequestBody): Response<ResponseBody>
    @GET("users") suspend fun users(): Response<ResponseBody>
    @PUT("users/{id}") suspend fun assign(@Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>
    @POST("users/{id}/recovery") suspend fun issue(@Path("id") id: String): Response<ResponseBody>
    @POST("login") suspend fun login(@Body body: RequestBody): Response<ResponseBody>
    @DELETE("session") suspend fun logout(): Response<ResponseBody>
    @GET("config") suspend fun config(): Response<ResponseBody>
    @GET("snapshot") suspend fun snapshot(): Response<ResponseBody>
    @POST("events") suspend fun event(@Body body: RequestBody): Response<ResponseBody>
    @POST("simulate") suspend fun simulate(): Response<ResponseBody>
    @POST("points") suspend fun createPoint(@Body body: RequestBody): Response<ResponseBody>
    @PUT("points/{id}") suspend fun updatePoint(@Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>
    @Multipart
    @PUT("points/{point}/evidence/{id}")
    suspend fun uploadEvidence(@Path("point") point: String, @Path("id") id: String,
        @Part("capturedAt") capturedAt: RequestBody, @Part image: MultipartBody.Part): Response<ResponseBody>
    @GET("points/{point}/evidence") suspend fun evidence(@Path("point") point: String): Response<ResponseBody>
    @Streaming
    @GET("points/{point}/evidence/{id}")
    suspend fun image(@Path("point") point: String, @Path("id") id: String): Response<ResponseBody>
    @DELETE("points/{id}") suspend fun archivePoint(@Path("id") id: String): Response<ResponseBody>
}

fun controlApi(url: String, token: () -> String): ControlApi {
    val client = httpClient().addInterceptor { chain ->
        val request = chain.request()
        val credential = token()
        chain.proceed(if (credential.isBlank()) request else request.newBuilder()
            .header("Authorization", "Bearer $credential").build())
    }.build()
    return Retrofit.Builder().baseUrl(url.trimEnd('/') + "/").client(client)
        .build().create(ControlApi::class.java)
}

private fun httpClient() = OkHttpClient.Builder()
    .connectTimeout(7, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
    .callTimeout(15, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false)

internal fun Response<ResponseBody>.text(): String {
    if (isSuccessful) return body()?.use { it.string() }.orEmpty()
    throw failure()
}

class ServiceFailure(val status: Int, message: String) : IllegalStateException(message)

fun Exception.userMessage(): String = when (this) {
    is java.net.SocketTimeoutException, is java.io.InterruptedIOException -> "Tiempo de espera agotado. Vuelva a intentar."
    is java.net.UnknownHostException, is java.net.ConnectException -> "Sin conexión. Revise la red y la URL del servidor."
    is javax.net.ssl.SSLException -> "No se pudo establecer una conexión segura"
    is java.io.IOException -> "Falló la comunicación. Revise la red y reintente."
    is org.json.JSONException -> "Formato de datos inválido"
    is SecurityException -> "Permiso denegado"
    is IllegalStateException, is IllegalArgumentException -> message ?: "Revise los datos ingresados"
    else -> "No se pudo completar la operación. Intente nuevamente."
}

internal fun Response<ResponseBody>.failure(): IllegalStateException {
    val details = errorBody()?.use { it.string() }.orEmpty()
    val message = runCatching { JSONObject(details).getString("error") }.getOrNull()
    return ServiceFailure(code(), message ?: when (code()) {
        401 -> "Sesión vencida o credenciales incorrectas"
        403 -> "Acceso denegado"
        409 -> "Datos duplicados o conflicto de sincronización"
        400 -> "Revise los datos ingresados"
        in 500..599 -> "Servicio no disponible"
        else -> "El servidor respondió HTTP ${code()}"
    })
}

data class CurrentWeather(
    val temperature_2m: Double?,
    val relative_humidity_2m: Int?,
    val precipitation: Double?,
    val weather_code: Int?,
    val time: String?
) {
    fun condition() = when (weather_code) {
        0 -> "Despejado"
        1, 2, 3 -> "Nubosidad"
        45, 48 -> "Niebla"
        51, 53, 55, 56, 57 -> "Llovizna"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Lluvia"
        71, 73, 75, 77, 85, 86 -> "Nieve"
        95, 96, 99 -> "Tormenta"
        else -> "Condición desconocida"
    }
}

data class Forecast(val current: CurrentWeather?)

interface WeatherApi {
    @GET("v1/forecast?current=temperature_2m,relative_humidity_2m,precipitation,weather_code&timezone=auto")
    suspend fun forecast(@Query("latitude") latitude: Double, @Query("longitude") longitude: Double): Forecast
}

class WeatherRepository(baseUrl: String = "https://api.open-meteo.com/") {
    private val api = Retrofit.Builder().baseUrl(baseUrl).client(httpClient().build())
        .addConverterFactory(GsonConverterFactory.create()).build().create(WeatherApi::class.java)

    suspend fun current(latitude: Double, longitude: Double): CurrentWeather {
        require(latitude in -90.0..90.0 && longitude in -180.0..180.0) { "Coordenadas inválidas" }
        val current = api.forecast(latitude, longitude).current
        require(current?.temperature_2m?.isFinite() == true && current.relative_humidity_2m != null &&
            current.relative_humidity_2m in 0..100 &&
            current.precipitation?.isFinite() == true && current.precipitation >= 0 &&
            current.weather_code != null && !current.time.isNullOrBlank()) {
            "Open-Meteo devolvió datos incompletos"
        }
        return current
    }
}
