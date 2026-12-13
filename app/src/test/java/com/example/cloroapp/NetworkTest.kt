package com.example.cloroapp

import com.example.cloroapp.network.WeatherRepository
import com.example.cloroapp.network.controlApi
import com.example.cloroapp.network.CurrentWeather
import com.example.cloroapp.network.userMessage
import com.example.cloroapp.network.ServiceFailure
import com.example.cloroapp.network.text
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.HttpException

class NetworkTest {
    @Test fun unauthorizedResponseSurfacesBackendMessage() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(403).setBody("""{"error":"Perfil sin permiso"}"""))
            val api = controlApi(server.url("/").toString()) { "test-token" }
            val error = runCatching { api.snapshot().text() }.exceptionOrNull()
            assertEquals("Perfil sin permiso", error?.message)
            val request = server.takeRequest()
            assertEquals("/snapshot", request.path)
            assertEquals("Bearer test-token", request.getHeader("Authorization"))
        }
    }

    @Test fun loginSendsJsonAndDoesNotAttachEmptyToken() = runBlocking {
        MockWebServer().use { server ->
            val json = """{"email":"user@cloro.demo","password":"test-only"}"""
            server.enqueue(MockResponse().setBody("""{"token":"sample"}"""))
            val api = controlApi(server.url("/").toString()) { "" }
            assertEquals("""{"token":"sample"}""", api.login(json.toRequestBody("application/json".toMediaType())).text())
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertEquals(json, request.body.readUtf8())
            assertNull(request.getHeader("Authorization"))
        }
    }

    @Test fun weatherParsesRealContractAndSendsNoControlToken() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""
                {"current":{"temperature_2m":25.2,"relative_humidity_2m":44,"precipitation":0.1,
                            "weather_code":61,"time":"2026-11-29T12:45"}}
            """.trimIndent()))
            val weather = WeatherRepository(server.url("/").toString()).current(-33.45, -70.66)
            assertEquals("Lluvia", weather.condition())
            assertEquals(44, weather.relative_humidity_2m)
            val request = server.takeRequest()
            assertEquals("-33.45", request.requestUrl?.queryParameter("latitude"))
            assertEquals("-70.66", request.requestUrl?.queryParameter("longitude"))
            assertNull(request.getHeader("Authorization"))
        }
    }

    @Test fun weatherFailsForIncompletePayloadAndHttpFailure() = runBlocking {
        MockWebServer().use { server ->
            val repo = WeatherRepository(server.url("/").toString())
            server.enqueue(MockResponse().setBody("""{"current":{"temperature_2m":20}}"""))
            server.enqueue(MockResponse().setResponseCode(503))
            assertTrue(runCatching { repo.current(-33.45, -70.66) }.exceptionOrNull() is IllegalArgumentException)
            assertTrue(runCatching { repo.current(-33.45, -70.66) }.exceptionOrNull() is HttpException)
        }
    }

    @Test fun validatesCoordinatesAndWeatherFields() = runBlocking {
        MockWebServer().use { server ->
            val repo = WeatherRepository(server.url("/").toString())
            for (coords in listOf(91.0 to 10.0, 1.0 to -181.0, Double.NaN to 0.0)) {
                assertTrue(runCatching { repo.current(coords.first, coords.second) }.isFailure)
            }
            assertEquals(0,server.requestCount)
            val valid = """{"current":{"temperature_2m":12.3,"relative_humidity_2m":45,"precipitation":1.2,"weather_code":0,"time":"now"}}"""
            for (json in listOf("{}",valid.replace("45","101"),valid.replace("1.2","-1"),valid.replace("now",""))) {
                server.enqueue(MockResponse().setBody(json))
                assertTrue(runCatching { repo.current(-33.45,-70.66) }.isFailure)
            }
            val groups = listOf(listOf(0),listOf(1,2,3),listOf(45,48),listOf(51,53,55,56,57),
                listOf(61,63,65,66,67,80,81,82),listOf(71,73,75,77,85,86),listOf(95,96,99),listOf(-1,null))
            val labels = listOf("Despejado","Nubosidad","Niebla","Llovizna","Lluvia","Nieve","Tormenta","Condición desconocida")
            groups.forEachIndexed { index, codes ->
                codes.forEach { assertEquals(labels[index], CurrentWeather(0.0,50,0.0,it,"now").condition()) }
            }
        }
    }

    @Test fun distinguishesNetworkErrorsAndInvalidResponses() = runBlocking {
        MockWebServer().use { server ->
            val api = controlApi(server.url("/").toString()) { "" }
            for (status in listOf(400,401,403,409,429,503)) {
                server.enqueue(MockResponse().setResponseCode(status).setBody("not json"))
                val failure = runCatching { api.snapshot().text() }.exceptionOrNull() as ServiceFailure
                assertEquals(status,failure.status)
                assertTrue(failure.userMessage().isNotBlank())
            }
        }
        assertTrue(java.net.SocketTimeoutException().userMessage().contains("espera"))
        assertTrue(java.net.ConnectException().userMessage().contains("conexión"))
        assertTrue(java.net.UnknownHostException().userMessage().contains("conexión"))
        assertTrue(javax.net.ssl.SSLException("").userMessage().contains("segura"))
        assertTrue(java.io.IOException().userMessage().contains("comunicación"))
        assertTrue(org.json.JSONException("").userMessage().contains("Formato"))
        assertTrue(SecurityException().userMessage().contains("Permiso"))
        assertFalse(Exception("sensitive").userMessage().contains("sensitive"))
    }

    @Test fun liveWeatherOverHttps() = runBlocking {
        org.junit.Assume.assumeTrue(System.getenv("CLORO_LIVE_WEATHER") == "true")
        val current = WeatherRepository().current(-33.45,-70.66)
        assertNotNull(current.temperature_2m)
        assertNotNull(current.relative_humidity_2m)
        assertNotNull(current.precipitation)
        assertNotNull(current.weather_code)
        assertTrue(current.condition().isNotBlank())
    }

    @Test fun pointCrudUsesRestVerbs() = runBlocking {
        MockWebServer().use { server ->
            val api = controlApi(server.url("/").toString()) { "supervisor" }
            val body = """{"name":"Tanque"}""".toRequestBody("application/json".toMediaType())
            server.enqueue(MockResponse().setResponseCode(201).setBody("{}"))
            server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            server.enqueue(MockResponse().setResponseCode(204))
            assertEquals("{}", api.createPoint(body).text())
            assertEquals("{}", api.updatePoint("p", body).text())
            assertEquals("", api.archivePoint("p").text())
            assertEquals("POST", server.takeRequest().method)
            assertEquals("PUT", server.takeRequest().method)
            assertEquals("DELETE", server.takeRequest().method)
        }
    }
}
