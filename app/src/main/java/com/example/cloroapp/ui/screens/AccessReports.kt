package com.example.cloroapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.cloroapp.viewmodel.CloroViewModel

@Composable fun ReportsScreen(vm:CloroViewModel) {
 if(!vm.can("export")){Text("Reportes disponibles para jefatura");return}
 var farm by rememberSaveable { mutableStateOf("") };var point by rememberSaveable { mutableStateOf("") };var days by rememberSaveable { mutableStateOf(7) };var kind by rememberSaveable { mutableStateOf("Mediciones") }
 var csv by remember { mutableStateOf("") };var result by remember { mutableStateOf("") }
 val context=LocalContext.current
 val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
  if(uri!=null) result=writeReport(context,uri,csv)
 }
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
  Text("Reportes e indicadores",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
  Text("Compara puntos y revisa su seguimiento")
  var filters by rememberSaveable { mutableStateOf(false) }
  OutlinedButton(onClick={filters=!filters},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(if(filters)"Ocultar filtros" else "Cambiar filtros · $days días")}
  AnimatedVisibility(filters) { Column {
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   FilterChip(farm.isBlank(),{farm="";point=""},label={Text("Todas las granjas")})
   vm.visiblePoints().distinctBy { it.farm }.forEach { p->FilterChip(farm==p.farm,{farm=p.farm;point=""},label={Text(p.farmName)}) }
  }
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
   FilterChip(point.isBlank(),{point=""},label={Text("Todos los puntos")})
   vm.visiblePoints().filter { farm.isBlank() || it.farm==farm }.forEach { p->FilterChip(point==p.id,{point=p.id},label={Text(p.id)}) }
  }
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(1,7,30).forEach { d->FilterChip(days==d,{days=d},label={Text(if(d==1)"24 horas" else "$d días")}) }}
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Mediciones","Alertas","Acciones").forEach { k->FilterChip(kind==k,{kind=k},label={Text(k)}) }}
  } }
  Text("$kind · ${if(farm.isBlank())"Todas las granjas" else farm} · ${if(point.isBlank())"Todos los puntos" else point} · $days días",style=MaterialTheme.typography.bodyMedium)
  val points=vm.visiblePoints().filter { (farm.isBlank() || it.farm==farm) && (point.isBlank() || it.id==point) };val ids=points.map { it.id };val cutoff=vm.now-days*86400000L
  Button(onClick={csv=vm.csv(kind,farm,point,days);exporter.launch("cloro_${kind.lowercase()}_${days}dias.csv")},modifier=Modifier.fillMaxWidth()){Text("Exportar $kind · CSV para Excel")}
  if(result.isNotBlank())Text(result)
  when(kind) {
   "Mediciones"->points.forEach { p->
    val rows=vm.readings(p.id).filter { it.time>=cutoff }
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
     Text("${p.id} · ${p.name}",fontWeight=FontWeight.Bold);Text(p.farmName)
     Text("Actual: ${vm.latest(p.id)?.let { vm.config.format(it.value) } ?: "—"} ppm")
     if(rows.isNotEmpty()) {
      Text("Promedio ${vm.config.format(rows.map { it.value }.average())} · Mínimo ${vm.config.format(rows.minOf { it.value })} · Máximo ${vm.config.format(rows.maxOf { it.value })}")
      if(point.isNotBlank())HistoryChart(rows)
     } else Text("Sin lecturas en el período")
    } }
   }
   "Alertas"->{val list=vm.data.incidents.filter { it.point in ids && it.opened>=cutoff };if(list.isEmpty())Text("Sin alertas en el período");list.forEach { i->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("${i.point} · ${i.direction}",fontWeight=FontWeight.Bold);Text("${if(i.closed)"Cerrada" else "Abierta"} · ${date(i.opened)}");if(i.closed)Text("Cierre ${date(i.closedAt)} · ${i.closedBy}")}} }}
   else->{val list=vm.data.actions.filter { it.point in ids && it.time>=cutoff };if(list.isEmpty())Text("Sin acciones en el período");list.forEach { a->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("${a.point} · ${a.resolution}",fontWeight=FontWeight.Bold);Text(a.text);Text("${a.author} · ${date(a.time)}")}} }}
  }
 }
}

internal fun writeReport(context: android.content.Context, uri: android.net.Uri, csv: String): String = try {
    val stream = context.contentResolver.openOutputStream(uri) ?: throw java.io.IOException()
    stream.bufferedWriter(Charsets.UTF_8).use { it.write(csv) }
    "Reporte guardado"
} catch (_: java.io.IOException) {
    "No se pudo guardar el reporte. Revise el espacio disponible."
} catch (_: SecurityException) {
    "Elija una carpeta con permiso de escritura."
}
