package com.example.cloroapp

import com.example.cloroapp.model.*
import com.example.cloroapp.model.AccountTask.*
import org.junit.Assert.*
import org.junit.Test

class ValidationTest {
    @Test fun differentRulesValidateEachField() {
        val rules: List<FieldRule> = listOf(Fields.email, Fields.chlorine, Fields.password, Fields.description, Fields.code)
        rules.forEach { assertNotNull(it.error("")) }
        listOf("NaN", "1e309", "-1", "4.3.2", "0x1.1p2").forEach { assertNotNull(Fields.chlorine.error(it)) }
        listOf("0", "1,55", "2.5").forEach { assertNull(Fields.chlorine.error(it)) }
        assertNull(Fields.sector.error(""))
        assertNotNull(Fields.sector.error("a".repeat(181)))
        assertNotNull(Fields.extras.error("a".repeat(1001)))
        assertNotNull(Fields.password.error("á".repeat(37)))
        assertNotNull(Fields.email.error("user@domain"))
        assertNotNull(Fields.code.error("12345"))
        assertNull(Fields.rules.error(companyConfig()))
        assertNotNull(Fields.rules.error("{}"))
        assertNotNull(Fields.rules.error(companyConfig().replace("\"normalMin\": 3", "\"normalMin\": 9")))
        val limits = mapOf("criticalLow" to "2", "normalMin" to "2", "normalMax" to "5", "criticalHigh" to "-1")
        assertNull(Fields.threshold(limits, "criticalLow"))
        assertNotNull(Fields.threshold(limits, "normalMin"))
        assertNull(Fields.threshold(limits, "normalMax"))
        assertNotNull(Fields.threshold(limits, "criticalHigh"))
        listOf("file://server", "https://user:pass@test.local", "https://test.local/?a=b", "http://host/#x")
            .forEach { assertNotNull(Fields.server.error(it)) }
        assertNull(Fields.server.error("http://10.0.2.2:8082"))
    }

    @Test fun accountFlowsSelectOnlyRelevantRules() {
        val form = AccountForm(REGISTER, "a@example.cl", "Eva", "old", "test-password", "test-password", "A".repeat(22))
        AccountTask.entries.forEach { assertTrue(form.copy(task=it).errors().isEmpty()) }
        assertEquals(setOf("email", "current"), AccountForm(LOGIN).errors().keys)
        assertEquals(setOf("name", "email", "password", "confirmation"), AccountForm(REGISTER).errors().keys)
        assertEquals(setOf("email"), AccountForm(REQUEST).errors().keys)
        assertEquals(setOf("code", "confirmation"), form.copy(task=RESET, code="!", confirmation="x").errors().keys)
        assertEquals(setOf("current"), form.copy(task=PASSWORD, current="").errors().keys)
        val member = Member("u","a@example.cl","Eva","Operario",listOf("F1"),true,false)
        assertNull(member.farmsError())
        assertNull(member.roleError())
        assertNotNull(member.copy(role="Administrador").roleError())
        for (farms in listOf(emptyList(), listOf("F4"), listOf("F1","F1"))) {
            assertNotNull(member.copy(farms=farms).farmsError())
        }
        val config = CompanyConfig(org.json.JSONObject(companyConfig()))
        assertTrue(config.allowed("Administrador", "users"))
        assertFalse(config.allowed("Administrador", "measure"))
        assertFalse(config.allowed("Supervisor", "users"))
    }
}
