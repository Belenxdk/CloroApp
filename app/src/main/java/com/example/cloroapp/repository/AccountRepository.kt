package com.example.cloroapp.repository

import com.example.cloroapp.model.*
import com.example.cloroapp.model.AccountTask.*
import com.example.cloroapp.network.ControlApi
import com.example.cloroapp.network.text
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.profile() = User(getString("id"), getString("name"),
    getJSONArray("roles").strings(), getJSONArray("farms").strings(), getString("email"))

class AccountRepository internal constructor(private val api: () -> ControlApi) {
    private fun JSONObject.body() = toString().toRequestBody("application/json".toMediaType())

    suspend fun submit(form: AccountForm): User? {
        require(form.errors().isEmpty()) { "Revise el formulario" }
        val body = JSONObject()
        if (form.task in listOf(REGISTER, REQUEST, RESET)) body.put("email", form.email.trim())
        if (form.task in listOf(REGISTER, RESET, PASSWORD)) {
            body.put("password", form.password).put("confirmation", form.confirmation)
        }
        when (form.task) {
            REGISTER -> api().register(body.put("name", form.name.trim()).body()).text()
            REQUEST -> api().requestCode(body.body()).text()
            RESET -> api().reset(body.put("token", form.code.trim()).body()).text()
            RENAME -> return JSONObject(api().rename(body.put("name", form.name.trim()).body()).text()).profile()
            PASSWORD -> api().password(body.put("current", form.current).body()).text()
            LOGIN -> error("Use el inicio de sesión")
        }
        return null
    }

    suspend fun members() = JSONArray(api().users().text()).mapObjects {
        Member(it.getString("id"), it.getString("email"), it.getString("name"), it.getString("role"),
            it.getJSONArray("farms").strings(), it.getBoolean("enabled"), it.getBoolean("recoveryRequested"))
    }

    suspend fun assign(member: Member) {
        require(member.roleError() == null && member.farmsError() == null) { "Revise rol y granjas" }
        api().assign(member.id, JSONObject().put("role", member.role).put("farms", JSONArray(member.farms))
            .put("enabled", member.enabled).body()).text()
    }

    suspend fun issue(id: String) = JSONObject(api().issue(id).text()).getString("token")
}
