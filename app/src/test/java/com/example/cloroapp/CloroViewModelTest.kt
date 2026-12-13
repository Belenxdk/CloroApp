package com.example.cloroapp

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.cloroapp.model.AccountTask.*
import com.example.cloroapp.model.Level
import com.example.cloroapp.repository.CloroRepository
import com.example.cloroapp.viewmodel.CloroViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import org.mockito.Mockito.mock

@OptIn(ExperimentalCoroutinesApi::class)
class CloroViewModelTest {
    @Test fun handlesMeasurementValidationAndRoleBasedAlertClosure() = verify { vm, advance, notifications ->
        vm.login("operario1@cloro.demo", "wrong")
        advance()
        assertNull(vm.user)
        assertTrue(vm.isError)
        vm.login("operario1@cloro.demo", "Cloro2026!")
        advance()
        assertEquals("Operario", vm.role)
        assertEquals(4, vm.visiblePoints().size)
        assertFalse(vm.can("close"))
        vm.saveReading("P01", "-1", "")
        advance()
        assertTrue(vm.isError)
        vm.saveReading("P05", "1,25", "")
        advance()
        assertTrue(vm.isError)
        vm.saveReading("P01", "1,25", "")
        advance()
        assertFalse(vm.isError)
        assertEquals(Level.CRITICAL, vm.level("P01"))
        assertTrue(notifications.any { it.contains("P01") })
        val original = vm.latest("P01")!!.id
        val incident = vm.data.incidents.first { it.point == "P01" && !it.closed }
        vm.updateIncident(incident.id, true)
        advance()
        assertTrue(vm.isError)
        vm.addAction("P01", incident.id, "x")
        advance()
        assertTrue(vm.isError)
        vm.addAction("P01", incident.id, "Verificación de equipo")
        advance()
        vm.logout()
        advance()
        assertNull(vm.user)
        vm.login("supervisor1@cloro.demo", "Cloro2026!")
        advance()
        vm.updateIncident(incident.id, true)
        advance()
        assertTrue(vm.isError)
        vm.updateIncident(incident.id, false)
        advance()
        assertTrue(vm.data.incidents.first { it.id == incident.id }.acknowledged)
        vm.saveReading("P01", "4.05", "", original, "Corrección de lectura")
        advance()
        assertEquals(original, vm.latest("P01")?.replaces)
        vm.updateIncident(incident.id, true)
        advance()
        assertTrue(vm.data.incidents.first { it.id == incident.id }.closed)
        assertTrue(vm.data.actions.first { it.incident == incident.id }.resolution.startsWith("Validada"))
    }

    @Test fun repeatsDoNotDuplicateNotificationsAndPreferencesAreRespected() = verify { vm, complete, notifications ->
        vm.login("supervisor1@cloro.demo","Cloro2026!")
        complete()
        for (value in listOf("1.2","1.3","1.5")) {
            vm.saveReading("P01",value,"")
            complete()
        }
        assertEquals(1,notifications.size)
        vm.saveReading("P01","6.5","")
        complete()
        assertEquals(2,notifications.size)
        vm.saveConfig(org.json.JSONObject(vm.defaultConfig()).put("notifyWarning",false).toString())
        complete()
        vm.saveReading("P01","2.3","")
        complete()
        assertEquals(2,notifications.size)
        vm.saveConfig(org.json.JSONObject(vm.defaultConfig()).put("notificationsEnabled",false).toString())
        complete()
        vm.saveReading("P01","1.1","")
        complete()
        assertEquals(2,notifications.size)
    }

    @Test fun filtersAndExportsReportsAndProtectsSpreadsheetCells() = verify { vm, advance, _ ->
        vm.login("operario1@cloro.demo", "Cloro2026!")
        advance()
        vm.saveReading("P01", "4.15", "=cmd")
        advance()
        assertTrue(runCatching { vm.csv() }.isFailure)
        vm.logout()
        advance()
        vm.login("jefatura1@cloro.demo", "Cloro2026!")
        advance()
        assertEquals(12, vm.visiblePoints().size)
        val csv = vm.csv(farm = "F1", point = "P01", days = 1)
        assertTrue(csv.contains("'=cmd"))
        assertFalse(csv.contains("P05"))
        assertTrue(vm.csv(kind = "Alertas").contains("gravedad"))
        assertTrue(vm.csv(kind = "Acciones").contains("descripcion"))
        vm.toggleOfflineMode(true)
        vm.refresh()
        advance()
        assertTrue(vm.message.contains("Sin conexión"))
    }

    @Test fun refreshSimulationAndSettingsRetainHistory() = verify { vm, advance, _ ->
        vm.login("supervisor1@cloro.demo", "Cloro2026!")
        advance()
        val initial = vm.data.readings.size
        vm.refresh()
        advance()
        assertEquals(initial, vm.data.readings.size)
        vm.generate()
        advance()
        assertEquals(initial + 4, vm.data.readings.size)
        vm.saveConfig("{}")
        advance()
        assertTrue(vm.isError)
        vm.saveConfig(vm.defaultConfig())
        advance()
        assertFalse(vm.isError)
        vm.setSource(false, "http://localhost:8082")
        advance()
        assertFalse(vm.demo)
        assertNull(vm.user)
        assertTrue(vm.data.points.isEmpty())
    }

    @Test fun connectedSupervisorCanManagePointsAndRefreshWithoutLosingPendingData() =
        verify { vm, complete, _ ->
            MockWebServer().use { server ->
                val point = """{"id":"P01","farm":"F1","farmName":"Norte","barn":"Galpón 1",
                    "barnId":"F1-G1","name":"Tanque"}"""
                val snapshot = """{"points":[$point],"synced":1}"""
                val rules = """{"normalMin":3,"normalMax":5,"criticalLow":2,"criticalHigh":6}"""
                fun respond(body: String) { server.enqueue(MockResponse().setBody(body)) }
                fun refreshResponse() { respond(snapshot); respond(rules) }
                vm.setSource(false, server.url("/").toString())
                complete()
                respond("""{"token":"token","user":{"id":"U10","name":"Supervisor","email":"supervisor1@cloro.demo","roles":["Supervisor"],"farms":["F1"]}}""")
                respond(rules)
                refreshResponse()
                vm.login("supervisor1@cloro.demo", "test-only")
                complete()
                assertEquals(vm.message, "Supervisor", vm.role)
                assertEquals("P01", vm.visiblePoints().single().id)
                assertEquals("Sin lectura", vm.direction("P01"))
                assertTrue(vm.stale("P01"))
                assertNotEquals("local", vm.evidenceNamespace())

                vm.toggleOfflineMode(true)
                vm.saveReading("P01", "4,25", "")
                complete()
                assertEquals(1, vm.pending)
                assertEquals(4.25, vm.latest("P01")?.value)
                vm.automaticRefresh()
                complete()
                assertEquals(4, server.requestCount)
                vm.toggleOfflineMode(false)

                respond("""{"accepted":true,"duplicate":false}""")
                refreshResponse()
                vm.automaticRefresh()
                complete()
                assertEquals(0, vm.pending)
                assertFalse(vm.isError)

                var completed = false
                respond("{}")
                refreshResponse()
                vm.savePoint(null, "F1-G1", "Tanque nuevo", "", "Tanque") { completed = true }
                complete()
                assertTrue(completed)
                assertEquals("Punto guardado", vm.message)
                completed = false
                server.enqueue(MockResponse().setResponseCode(204))
                refreshResponse()
                vm.archivePoint("P01") { completed = true }
                complete()
                assertTrue(completed)
                assertTrue(vm.message.contains("archivado"))
                respond("""{"generated":true}""")
                refreshResponse()
                vm.generate()
                complete()
                assertTrue(vm.message.contains("ronda simulada"))
                server.enqueue(MockResponse().setResponseCode(204))
                vm.logout()
                complete()
                assertNull(vm.user)
                assertEquals(17, server.requestCount)
            }
        }

    @Test fun administratorCanIssueAndAssignButCannotMeasure() = verify { vm, complete, _ ->
        MockWebServer().use { server ->
            fun respond(body: String) { server.enqueue(MockResponse().setBody(body)) }
            vm.setSource(false, server.url("/").toString())
            complete()
            val profile = """{"id":"U16","name":"Admin","email":"admin1@cloro.demo","roles":["Administrador"],"farms":[]}"""
            val list = """[{"id":"M","name":"Eva","email":"eva@example.cl","role":"Operario","farms":["F1"],"enabled":true,"recoveryRequested":true}]"""
            respond("""{"token":"demo","user":$profile}""")
            respond("{}")
            respond(list)
            vm.login("admin1@cloro.demo","test-only")
            complete()
            assertFalse(vm.can("measure"))
            assertTrue(vm.members.single().recoveryRequested)
            respond("""{"token":"one-time"}""")
            var code = ""
            vm.issueCode("M") { code=it }
            complete()
            assertEquals("one-time",code)
            assertFalse(vm.members.single().recoveryRequested)
            respond("{}")
            vm.assign(vm.members.single().copy(enabled=false)) {}
            complete()
            assertFalse(vm.members.single().enabled)
            respond("[]")
            vm.refresh()
            complete()
            assertTrue(vm.members.isEmpty())
            server.enqueue(MockResponse().setResponseCode(401))
            vm.refresh()
            complete()
            assertNull(vm.user)
            assertTrue(vm.isError)
        }
    }

    @Test fun accountFormsPublishResultsAndClearSession() = verify { vm, complete, _ ->
        val form = com.example.cloroapp.model.AccountForm(REGISTER, "a@example.cl","Ana","test-old","test-password","test-password","A".repeat(22))
        vm.submit(form) {}
        complete()
        assertTrue(vm.isError)
        vm.dismissMessage()
        assertTrue(vm.message.isEmpty())
        MockWebServer().use { server ->
            vm.setSource(false, server.url("/").toString())
            complete()
            for (task in listOf(REGISTER,REQUEST,RESET,RENAME,PASSWORD)) {
                server.enqueue(MockResponse().setBody(if(task==RENAME)
                    """{"id":"M","name":"Ana","roles":["Operario"],"farms":["F1"],"email":"a@example.cl"}""" else ""))
                var done = false
                vm.submit(form.copy(task=task)) { done=true }
                complete()
                assertTrue(vm.message,done)
                if(task==RENAME) assertEquals("Ana",vm.user?.name)
            }
            assertNull(vm.user)
        }
    }

    private fun verify(block: (CloroViewModel, () -> Unit, List<String>) -> Unit) {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val notifications = mutableListOf<String>()
        var instant = System.currentTimeMillis() + 1_000
        val vm = CloroViewModel(mock(Application::class.java),
            CloroRepository(memoryPreferences(), companyConfig()), { _, title, _ -> notifications.add(title) },
            dispatcher, { ++instant })
        try {
            block(vm, {
                val timeout = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(6)
                do {
                    dispatcher.scheduler.runCurrent()
                    if (!vm.busy) break
                    Thread.sleep(2)
                } while (System.nanoTime() < timeout)
                assertFalse("El ViewModel no terminó la operación", vm.busy)
            }, notifications)
        } finally {
            vm.viewModelScope.cancel()
            dispatcher.scheduler.runCurrent()
            Dispatchers.resetMain()
        }
    }
}
