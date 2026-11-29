package com.example.cloroapp

import com.example.cloroapp.network.WeatherRepository
import com.example.cloroapp.network.controlApi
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
