package com.example.cloroapp.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cloroapp.model.Fields
import com.example.cloroapp.model.Point
import com.example.cloroapp.viewmodel.CloroViewModel

@Composable
fun PointAdministration(vm: CloroViewModel, points: List<Point>) {
    var opened by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<Point?>(null) }
    var confirmation by remember { mutableStateOf(false) }
    if (!opened) {
        OutlinedButton(onClick = { opened = true }) { Text("Administrar puntos") }
        return
    }
    val barns = points.filter { it.barnId.isNotBlank() && (edit == null || it.farm == edit?.farm) }
        .distinctBy { it.barnId }
    var barn by remember(edit) { mutableStateOf(edit?.barnId ?: barns.firstOrNull()?.barnId.orEmpty()) }
    var name by remember(edit) { mutableStateOf(edit?.name.orEmpty()) }
    var location by remember(edit) { mutableStateOf(edit?.location.orEmpty()) }
    var type by remember(edit) { mutableStateOf(edit?.type.orEmpty()) }

    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Administrar puntos", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(edit == null, { edit = null }, label = { Text("Nuevo punto") })
                points.forEach { point ->
                    FilterChip(edit?.id == point.id, { edit = point }, label = { Text(point.name) })
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                barns.forEach { point ->
                    FilterChip(barn == point.barnId, { barn = point.barnId },
                        label = { Text("${point.farmName} · ${point.barn}") })
                }
            }
            var submitted by remember(edit) { mutableStateOf(false) }
            val nameError=Fields.name.error(name)
            val sectorError=Fields.sector.error(location)
            val typeError=Fields.type.error(type)
            if (barn.isBlank()) Text("Seleccione un galpón disponible", color=MaterialTheme.colorScheme.error)
            FormField("Nombre", name, {name=it}, nameError.takeIf { submitted || name.isNotEmpty() })
            FormField("Sector opcional", location, {location=it}, sectorError)
            FormField("Tipo", type, {type=it}, typeError.takeIf { submitted || type.isNotEmpty() })
            Button(enabled = !vm.busy && !vm.offline && barn.isNotBlank(), onClick = {
                submitted=true
                if (nameError==null && sectorError==null && typeError==null)
                vm.savePoint(edit?.id, barn, name, location, type) { opened = false }
            }) { Text("Guardar punto") }
            if (edit?.active == true) {
                OutlinedButton(enabled = !vm.busy && !vm.offline, onClick = { confirmation = true }) {
                    Text("Archivar punto")
                }
            }
            TextButton(onClick = { opened = false; edit = null }) { Text("Cerrar administración") }
        }
    }
    if (confirmation) {
        AlertDialog(
            onDismissRequest = { confirmation = false },
            title = { Text("Archivar punto") },
            text = { Text("Se conservarán las mediciones y alertas anteriores.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmation = false
                    edit?.id?.let { id -> vm.archivePoint(id) { opened = false; edit = null } }
                }) { Text("Archivar") }
            },
            dismissButton = { TextButton(onClick = { confirmation = false }) { Text("Cancelar") } }
        )
    }
}
