package com.example.cloroapp

import com.example.cloroapp.model.*
import com.example.cloroapp.repository.CloroRepository
import java.io.File
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class RepositoryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun evidenceUsesMultipartAndRetainsDownloadAcrossQueries() = runBlocking {
        MockWebServer().use { server ->
            val repo = CloroRepository(memoryPreferences(), companyConfig())
            repo.demo = false
            repo.apiUrl = server.url("/").toString()
            val image = temporary.newFile("1800-evidence.jpg").apply {
                writeBytes(byteArrayOf(-1, -40, -1, -39))
            }
            server.enqueue(MockResponse().setResponseCode(204))
            repo.uploadEvidence("P01", image)
            val upload = server.takeRequest()
            assertEquals("PUT", upload.method)
            assertEquals("/points/P01/evidence/1800-evidence", upload.path)
            assertTrue(upload.getHeader("Content-Type")!!.startsWith("multipart/form-data"))
            val form = upload.body.readUtf8()
            assertTrue(form.contains("name=\"capturedAt\""))
            assertTrue(form.contains("name=\"image\""))
            val downloads = temporary.newFolder("downloads")
            val metadata = """[{"id":"1800-evidence"}]"""
            server.enqueue(MockResponse().setBody(metadata))
            server.enqueue(MockResponse().setBody(okio.Buffer().write(image.readBytes())))
            repo.retrieveEvidence("P01", downloads)
            assertArrayEquals(image.readBytes(), File(downloads, image.name).readBytes())
            server.enqueue(MockResponse().setBody(metadata))
            repo.retrieveEvidence("P01", downloads)
            assertEquals(4, server.requestCount)
            server.enqueue(MockResponse().setBody("""[{"id":"../escape"}]"""))
            assertTrue(runCatching { repo.retrieveEvidence("P01", downloads) }.isFailure)
            assertEquals(listOf(image.name), downloads.list()!!.toList())
        }
    }

    @Test fun sourcesAndUsersHaveSeparateCaches() = runBlocking {
        val defaults = companyConfig()
        val preferences = memoryPreferences()
        val config = CompanyConfig(JSONObject(defaults))
        val local = CloroRepository(preferences, defaults)
        val user = local.authenticate(" OPERARIO1@CLORO.DEMO ", "Cloro2026!", config)
        assertEquals("U01", user.id)
        assertTrue(local.demo)
        val old = CloroRepository.demoSnapshot(config)
        local.commit(old, JSONObject().put("id", "discarded-local-event"))
        assertTrue(local.pending().isEmpty())
        val restored = CloroRepository(preferences, defaults)
        assertEquals(old, restored.load())
        restored.demo = false
        restored.owner = "U01"
        assertTrue(restored.load().points.isEmpty())
        restored.commit(old, JSONObject().put("id", "connected-event"))
        assertEquals(1, restored.pending().size)
        restored.owner = "U02"
        assertTrue(restored.pending().isEmpty())
        restored.owner = "U01"
        restored.apiUrl = "https://cloro.example.invalid"
        assertTrue(restored.pending().isEmpty())
    }

    @Test fun remoteProfilesAreAuthoritativeAndFailedSyncPreservesQueue() = runBlocking {
        MockWebServer().use { server ->
            val defaults = companyConfig()
            val repo = CloroRepository(memoryPreferences(), defaults)
            repo.demo = false
            repo.apiUrl = server.url("/").toString()
            server.enqueue(MockResponse().setBody("""
                {"token":"seed-token","user":{"id":"live","name":"Nombre real","roles":["Supervisor"],
                 "farms":["F2"],"email":"live@example.invalid"}}
            """.trimIndent()))
            val profile = repo.authenticate("live@example.invalid", "test-only", CompanyConfig(JSONObject(defaults)))
            assertEquals(listOf("F2"), profile.farms)
            assertEquals("live", repo.owner)
            val event = JSONObject().put("id", "same-id")
            repo.commit(Snapshot(synced = 7), event)
            server.enqueue(MockResponse().setResponseCode(503).setBody("""{"error":"No disponible"}"""))
            assertEquals("No disponible", runCatching { repo.flush() }.exceptionOrNull()?.message)
            assertEquals(listOf(event.toString()), repo.pending())
            assertEquals(7L, repo.load().synced)
            server.enqueue(MockResponse().setBody("""{"accepted":true,"duplicate":true}"""))
            repo.flush()
            assertTrue(repo.pending().isEmpty())
            server.enqueue(MockResponse().setBody("""{"normalMin":3}"""))
            assertEquals(3, repo.remoteConfig().getInt("normalMin"))
            server.enqueue(MockResponse().setBody("""{"synced":8}"""))
            assertEquals(8L, repo.fetch().synced)
            server.enqueue(MockResponse().setBody("{}"))
            repo.generateRemote()
            server.enqueue(MockResponse().setResponseCode(204))
            repo.logout()
            assertTrue(repo.token.isEmpty())
            assertEquals("/login", server.takeRequest().path)
            assertEquals("Bearer seed-token", server.takeRequest().getHeader("Authorization"))
        }
    }

    @Test fun conflictAfterRestartPreservesOnlyTheOutstandingEvents() = runBlocking {
        MockWebServer().use { server ->
            val prefs = memoryPreferences()
            val repo = CloroRepository(prefs,companyConfig())
            repo.demo = false
            repo.apiUrl = server.url("/").toString()
            repo.owner = "U03"
            val snapshot = Snapshot(readings=listOf(Reading("m","P01",4.0,1)))
            val first = JSONObject().put("id","first")
            val last = JSONObject().put("id","last")
            repo.commit(snapshot,first)
            repo.commit(snapshot,last)
            val restored = CloroRepository(prefs,companyConfig()).apply { owner = "U03" }
            assertEquals(snapshot,restored.load())
            server.enqueue(MockResponse().setBody("""{"duplicate":true,"accepted":true}"""))
            server.enqueue(MockResponse().setResponseCode(409))
            assertTrue(runCatching { restored.flush() }.isFailure)
            assertEquals(listOf(last.toString()),restored.pending())
            server.enqueue(MockResponse().setBody("""{"accepted":true}"""))
            restored.flush()
            assertTrue(restored.pending().isEmpty())
            assertEquals(snapshot,restored.load())
        }
    }

    @Test fun rejectsDamagedImagesWithoutLeavingFiles() = runBlocking {
        MockWebServer().use { server ->
            val repo = CloroRepository(memoryPreferences(),companyConfig())
            repo.apiUrl = server.url("/").toString()
            val dir = temporary.newFolder("empty")
            for (image in listOf("bad","invalid")) {
                server.enqueue(MockResponse().setBody("""[{"id":"1-test"}]"""))
                server.enqueue(MockResponse().setBody(image))
                assertTrue(runCatching { repo.retrieveEvidence("P01",dir) }.isFailure)
                assertEquals(0,dir.list()!!.size)
            }
        }
    }

    @Test fun rejectsInvalidSourcesAndPersistedRules() {
        val defaults = companyConfig()
        val repo = CloroRepository(memoryPreferences(), defaults)
        listOf("file:///data/local", "https://user:password@example.invalid", "https://localhost?x=1").forEach { url ->
            assertTrue(runCatching { repo.apiUrl = url }.isFailure)
        }
        repo.saveConfig(JSONObject(defaults).put("staleMinutes", 10).toString())
        assertEquals(10, JSONObject(repo.configText()).getInt("staleMinutes"))
        assertTrue(runCatching { repo.saveConfig(JSONObject(defaults).put("staleMinutes", 0).toString()) }.isFailure)
        assertEquals(10, JSONObject(repo.configText()).getInt("staleMinutes"))
    }
}
