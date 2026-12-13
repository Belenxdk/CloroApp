package com.example.cloroapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import com.example.cloroapp.model.*
import com.example.cloroapp.model.AccountTask.*
import com.example.cloroapp.viewmodel.CloroViewModel

@Composable
fun FormField(label: String, value: String, change: (String) -> Unit, error: String?,
              hint: String = "", kind: KeyboardType = KeyboardType.Text, enabled: Boolean = true) {
    val secret = kind == KeyboardType.Password
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        isError = error != null, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = kind, autoCorrectEnabled = false),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (error == null) null else ({ Text("⚠", Modifier.semantics { contentDescription = "Error" }) }),
        supportingText = if (hint.isBlank() && error == null) null else ({
            Text(error ?: hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }))
}

@Composable
fun Feedback(vm: CloroViewModel) {
    AnimatedVisibility(vm.busy) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
    AnimatedContent(vm.message to vm.isError, label = "Resultado") { (text, failed) ->
        if (text.isNotBlank()) Text(text, Modifier.padding(horizontal=16.dp,vertical=6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }, style=MaterialTheme.typography.bodyMedium,
            color=if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}

private val AccountTask.title get() = when (this) {
    LOGIN -> "Ingresar"
    REGISTER -> "Solicitar registro"
    REQUEST -> "Solicitar recuperación"
    RESET -> "Restablecer contraseña"
    RENAME -> "Guardar nombre"
    PASSWORD -> "Cambiar contraseña"
}

@Composable
private fun AccountEditor(vm: CloroViewModel, task: AccountTask, initialEmail: String = "",
                          completed: (String) -> Unit) {
    var form by remember(task) { mutableStateOf(AccountForm(task, email=initialEmail, name=vm.user?.name.orEmpty())) }
    var attempted by remember(task) { mutableStateOf(false) }
    val errors = form.errors()
    fun issue(key: String) = if (attempted) errors[key] else null
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (task == REGISTER) Text("La cuenta quedará pendiente de aprobación y asignación de granjas.")
        if (task == REQUEST) Text("En el laboratorio, el administrador verifica su identidad y le entrega un código privado.")
        if (task == RESET) Text("Use el código del administrador antes de que transcurran 10 minutos.")
        if (task == REGISTER || task == RENAME)
            FormField("Nombre", form.name, { form=form.copy(name=it) }, issue("name"), enabled= !vm.busy)
        if (task != RENAME && task != PASSWORD)
            FormField("Correo electrónico", form.email, { form=form.copy(email=it) }, issue("email"),
                kind=KeyboardType.Email, enabled= !vm.busy)
        if (task == RESET)
            FormField("Código de recuperación", form.code, { form=form.copy(code=it) }, issue("code"),
                kind=KeyboardType.Password, enabled= !vm.busy)
        if (task == LOGIN || task == PASSWORD)
            FormField(if (task == LOGIN) "Contraseña" else "Contraseña actual", form.current,
                { form=form.copy(current=it) }, issue("current"), kind=KeyboardType.Password, enabled= !vm.busy)
        if (task == REGISTER || task == PASSWORD || task == RESET) {
            FormField("Nueva contraseña", form.password, { form=form.copy(password=it) }, issue("password"),
                "Al menos 10 caracteres y hasta 72 bytes", KeyboardType.Password, !vm.busy)
            FormField("Confirmar contraseña", form.confirmation, { form=form.copy(confirmation=it) },
                issue("confirmation"), kind=KeyboardType.Password, enabled= !vm.busy)
        }
        Button(onClick = {
            attempted = true
            vm.dismissMessage()
            if (errors.isEmpty()) {
                if (task == LOGIN) vm.login(form.email.trim(), form.current)
                else vm.submit(form) { completed(form.email) }
            }
        }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth().heightIn(min=50.dp)) {
            Text(if (vm.busy) "Procesando…" else task.title)
        }
    }
}

@Composable
fun LoginScreen(vm: CloroViewModel) {
    var task by rememberSaveable { mutableStateOf(LOGIN) }
    var email by remember { mutableStateOf("") }
    var connection by rememberSaveable { mutableStateOf(false) }
    var local by remember { mutableStateOf(vm.demo) }
    var url by remember { mutableStateOf(vm.api) }
    fun open(next: AccountTask) {
        vm.dismissMessage()
        task = next
        connection = false
    }
    BackHandler(task != LOGIN || connection) { if (!vm.busy) open(LOGIN) }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(),
        contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max=500.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Brand()
            Text(if (vm.demo) "Demostración local" else "Servicios de CloroApp", style=MaterialTheme.typography.labelLarge)
            Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(18.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(if(task==LOGIN) "Iniciar sesión" else task.title, style=MaterialTheme.typography.titleLarge)
                    AnimatedContent(task, label="Acceso") { page ->
                        AccountEditor(vm, page, email) {
                            email = it
                            task = if (page == REQUEST) RESET else LOGIN
                        }
                    }
                    Feedback(vm)
                }
            }
            if (task != LOGIN) {
                if (task == REQUEST) TextButton({ open(RESET) }, enabled= !vm.busy) { Text("Ya tengo un código") }
                TextButton({ open(LOGIN) }, enabled= !vm.busy) { Text("Volver al inicio de sesión") }
            } else {
                if (!vm.demo) {
                    OutlinedButton({ open(REGISTER) }, Modifier.fillMaxWidth(), enabled= !vm.busy) { Text("Crear cuenta") }
                    TextButton({ open(REQUEST) }, enabled= !vm.busy) { Text("Olvidé mi contraseña") }
                } else {
                    Text("Para registrarse o recuperar su cuenta, active la conexión al servidor.")
                    var help by remember { mutableStateOf(false) }
                    TextButton({ help= !help }) { Text("Ver cuentas de demostración") }
                    AnimatedVisibility(help) {
                        Text("operario1@cloro.demo\nsupervisor1@cloro.demo\njefatura1@cloro.demo\nClave local de ejemplo: Cloro2026!")
                    }
                }
                OutlinedButton({ connection= !connection }, Modifier.fillMaxWidth(), enabled= !vm.busy) {
                    Text(if (connection) "Ocultar conexión" else "Configurar conexión")
                }
                AnimatedVisibility(connection) {
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Switch(local, {local=it})
                            Text("Usar demostración local", Modifier.padding(start=10.dp))
                        }
                        if (!local) FormField("URL de Control", url, { url=it }, Fields.server.error(url),
                            "Emulador 10.0.2.2 · USB con ADB 127.0.0.1", KeyboardType.Uri)
                        Button({
                            vm.setSource(local,url)
                            connection=false
                        }, enabled= !vm.busy && (local || Fields.server.error(url)==null)) { Text("Guardar conexión") }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(vm: CloroViewModel) {
    val user = vm.user ?: return
    var changing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Mi perfil", style=MaterialTheme.typography.headlineMedium)
        Text(user.email)
        Text("${vm.role} · ${user.farms.joinToString().ifEmpty { "Sin granjas asignadas" }}")
        if (vm.demo) Text("Cuenta local de ejemplo. Conéctese al servidor para editar su perfil.")
        else {
            AnimatedContent(changing, label="Edición") { password ->
                AccountEditor(vm, if (password) PASSWORD else RENAME) {}
            }
            TextButton({ changing= !changing; vm.dismissMessage() }, enabled= !vm.busy) {
                Text(if (changing) "Volver al perfil" else "Cambiar contraseña")
            }
        }
        OutlinedButton(vm::logout, enabled= !vm.busy) { Text("Cerrar sesión") }
    }
}
