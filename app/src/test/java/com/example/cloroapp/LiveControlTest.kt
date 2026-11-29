package com.example.cloroapp

import com.example.cloroapp.model.Codec
import com.example.cloroapp.model.CompanyConfig
import com.example.cloroapp.model.Coordinates
import com.example.cloroapp.model.Reading
import com.example.cloroapp.model.Snapshot
import com.example.cloroapp.repository.CloroRepository
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class LiveControlTest {
    @Test fun retrofitSynchronizesPointAndReadingWithRunningSpringBoot() = runBlocking {
        val url = System.getenv("CLORO_LIVE_CONTROL_URL")
        val password = System.getenv("CLORO_DEMO_PASSWORD")
        assumeTrue("Requiere servicios de laboratorio y CLORO_LIVE_CONTROL_URL", url != null && password != null)
        val defaults = companyConfig()
        val config = CompanyConfig(JSONObject(defaults))
        val repo = CloroRepository(memoryPreferences(), defaults)
        repo.demo = false
        repo.apiUrl = checkNotNull(url)
        repo.authenticate("supervisor1@cloro.demo", checkNotNull(password), config)
        val label = "Retrofit QA ${UUID.randomUUID()}"
        repo.savePoint(null, "F1-G1", label, "Laboratorio", "Tanque")
        val point = repo.fetch().points.single { it.name == label }
        try {
            repo.savePoint(point.id, "F1-G2", "$label editado", "Laboratorio", "Línea")
            val time = System.currentTimeMillis()
            val reading = Reading(UUID.randomUUID().toString(), point.id, 4.2, time,
                coordinates = Coordinates(-33.45, -70.66, 12.0, time - 1))
            val delta = Snapshot(readings = listOf(reading))
            val event = JSONObject().put("id", UUID.randomUUID().toString()).put("type", "reading")
                .put("payload", JSONObject(Codec.encode(delta)))
            repo.commit(delta, event)
            assertEquals(1, repo.pending().size)
            repo.flush()
            assertTrue(repo.pending().isEmpty())
            repo.logout()
            repo.authenticate("operario1@cloro.demo", password, config)
            val snapshot = repo.fetch()
            val persisted = snapshot.readings.single { it.id == reading.id }
            assertEquals(reading.coordinates, persisted.coordinates)
            assertEquals("U10", persisted.author)
            assertEquals("$label editado", snapshot.points.single { it.id == point.id }.name)
        } finally {
            repo.logout()
            repo.authenticate("supervisor1@cloro.demo", password, config)
            repo.archivePoint(point.id)
            assertFalse(repo.fetch().points.single { it.id == point.id }.active)
            repo.logout()
        }
    }
}
