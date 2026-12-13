package com.example.cloroapp.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cloroapp.model.Member
import com.example.cloroapp.viewmodel.CloroViewModel

@Composable
fun UserAdministration(vm: CloroViewModel) {
    if (vm.demo || !vm.can("users")) return
    var code by remember { mutableStateOf("") }
    var verify by remember { mutableStateOf<Member?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal=16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Text("Usuarios", style=MaterialTheme.typography.headlineMedium)
            Text("${vm.members.count { !it.enabled }} pendientes o suspendidos · ${vm.members.count { it.recoveryRequested }} recuperaciones")
            if (vm.members.isEmpty() && !vm.busy) Text("Sin cuentas disponibles. Pulse Actualizar para reintentar.")
        }
        items(vm.members.sortedByDescending { it.recoveryRequested }, key={it.id}) { user ->
            var expanded by remember(user) { mutableStateOf(false) }
            var edited by remember(user) { mutableStateOf(user) }
            Card(Modifier.fillMaxWidth().animateContentSize()) {
                Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(user.name, style=MaterialTheme.typography.titleMedium)
                    Text(user.email)
                    Text(if(user.enabled) "${user.role} · ${user.farms.joinToString()}" else "Pendiente o suspendida")
                    if (user.recoveryRequested) Button({ verify=user }, enabled= !vm.busy) { Text("Revisar recuperación") }
                    TextButton({ expanded= !expanded; edited=user }, enabled= !vm.busy) {
                        Text(if(expanded) "Cancelar" else "Editar asignación")
                    }
                    if (expanded) {
                        Text("Rol")
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            Member.roles.forEach { role ->
                                FilterChip(edited.role==role, { edited=edited.copy(role=role) }, label={ Text(role) })
                            }
                        }
                        edited.roleError()?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                        Text("Granjas autorizadas")
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Member.available.forEach { farm ->
                                val selected = farm in edited.farms
                                FilterChip(selected, {
                                    edited=edited.copy(farms=if(selected) edited.farms-farm else edited.farms+farm)
                                }, label={ Text(farm) })
                            }
                        }
                        edited.farmsError()?.let { Text(it,color=MaterialTheme.colorScheme.error) }
                        Button({ vm.assign(edited.copy(enabled=true)) { expanded=false } },
                            enabled= !vm.busy && edited.farmsError()==null && edited.roleError()==null) {
                            Text(if(user.enabled) "Guardar asignación" else "Aprobar y activar")
                        }
                        if (user.enabled) OutlinedButton({ vm.assign(user.copy(enabled=false)) { expanded=false } },
                            enabled= !vm.busy) { Text("Suspender acceso") }
                    }
                }
            }
        }
    }
    verify?.let { member ->
        AlertDialog(onDismissRequest={ verify=null }, title={ Text("Verificar identidad") },
            text={ Text("Confirme presencialmente que la persona controla ${member.email}. Entregue el código en privado.") },
            confirmButton={ TextButton({
                verify=null
                vm.issueCode(member.id) { code=it }
            }, enabled= !vm.busy) { Text("Identidad verificada") } },
            dismissButton={ TextButton({verify=null}) { Text("Cancelar") } })
    }
    if (code.isNotEmpty()) AlertDialog(onDismissRequest={code=""}, title={Text("Código de un solo uso")},
        text={ SelectionContainer { Text(code) } },
        confirmButton={ TextButton({code=""}) { Text("Ocultar código") } })
}
