package com.example.cloroapp.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONException
import org.json.JSONObject

fun interface FieldRule {
    fun error(value: String): String?
}

// Reglas comunes de texto y validaciones específicas según el campo.
open class TextRule(private val min: Int, private val max: Int) : FieldRule {
    final override fun error(value: String): String? = when {
        value.trim().length < min -> if (min == 1) "Campo obligatorio" else "Escriba al menos $min caracteres"
        value.length > max -> "Máximo $max caracteres"
        else -> checkFormat(value)
    }

    protected open fun checkFormat(value: String): String? = null
}

object Fields {
    val name = TextRule(1, 120)
    val sector = TextRule(0, 180)
    val type = TextRule(1, 80)
    val description = TextRule(5, 1000)
    val extras = TextRule(0, 1000)
    val email = object : TextRule(1, 150) {
        override fun checkFormat(value: String) =
            if (Regex("""[^\s@]+@[^\s@.]+(?:\.[^\s@.]+)+""").matches(value)) null else "Use nombre@empresa.cl"
    }
    private class Password(min: Int) : TextRule(min, 72) {
        override fun checkFormat(value: String) =
            if (value.toByteArray().size > 72) "Máximo 72 bytes en UTF-8" else null
    }
    val current: FieldRule = Password(1)
    val password: FieldRule = Password(10)
    val code = object : TextRule(1, 22) {
        override fun checkFormat(value: String) =
            if (value.matches(Regex("[A-Za-z0-9_-]{22}"))) null else "Código de 22 caracteres"
    }
    val chlorine = object : TextRule(1, 32) {
        override fun checkFormat(value: String): String? {
            val number = value.replace(',', '.').toDoubleOrNull()
            return if (number != null && number in 0.0..Float.MAX_VALUE.toDouble() &&
                value.matches(Regex("""\d+(?:[.,]\d+)?"""))) null else "Use un número no negativo, por ejemplo 3,50"
        }
    }
    val server = FieldRule { value ->
        val url = value.trim().toHttpUrlOrNull()
        if (url == null || url.username.isNotEmpty() || url.password.isNotEmpty() ||
            url.query != null || url.fragment != null) "Use una URL HTTP o HTTPS sin credenciales ni parámetros" else null
    }
    val rules = FieldRule { value ->
        try {
            CompanyConfig(JSONObject(value)).validate()
            null
        } catch (_: JSONException) {
            "Revise el formato JSON y los campos obligatorios"
        } catch (error: IllegalArgumentException) {
            error.message ?: "Configuración inválida"
        }
    }

    fun threshold(values: Map<String, String>, key: String): String? {
        val keys = listOf("criticalLow", "normalMin", "normalMax", "criticalHigh")
        val index = keys.indexOf(key)
        val value = values.getValue(key)
        chlorine.error(value)?.let { return it }
        val previous = keys.getOrNull(index - 1)?.let { values[it]?.replace(',', '.')?.toDoubleOrNull() }
        return if (previous != null && previous >= value.replace(',', '.').toDouble())
            "Debe superar el límite anterior" else null
    }
}

enum class AccountTask { LOGIN, REGISTER, REQUEST, RESET, RENAME, PASSWORD }

data class AccountForm(
    val task: AccountTask, val email: String = "", val name: String = "", val current: String = "",
    val password: String = "", val confirmation: String = "", val code: String = ""
) {
    fun errors(): Map<String, String> = buildMap {
        fun field(key: String, rule: FieldRule, value: String) {
            rule.error(value)?.let { put(key, it) }
        }
        if (task != AccountTask.RENAME && task != AccountTask.PASSWORD) field("email", Fields.email, email.trim())
        if (task == AccountTask.REGISTER || task == AccountTask.RENAME) field("name", Fields.name, name)
        if (task == AccountTask.LOGIN || task == AccountTask.PASSWORD) field("current", Fields.current, current)
        if (task == AccountTask.RESET) field("code", Fields.code, code.trim())
        if (task in setOf(AccountTask.REGISTER, AccountTask.RESET, AccountTask.PASSWORD)) {
            field("password", Fields.password, password)
            if (confirmation != password || confirmation.isBlank()) put("confirmation", "Las contraseñas no coinciden")
        }
    }
}

data class Member(val id: String, val email: String, val name: String, val role: String,
                  val farms: List<String>, val enabled: Boolean, val recoveryRequested: Boolean) {
    fun roleError() = if (role !in roles) "Seleccione un rol operativo o de consulta" else null
    fun farmsError() = if (farms.isEmpty() || !available.containsAll(farms) || farms.distinct() != farms)
        "Seleccione al menos una granja sin repetir" else null

    companion object {
        val roles = listOf("Operario", "Supervisor", "Jefatura")
        val available = listOf("F1", "F2", "F3")
    }
}
