package com.example.cloroapp.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.cloroapp.location.captureLocation
import com.example.cloroapp.location.hasCloroLocation
import com.example.cloroapp.model.Coordinates
import com.example.cloroapp.network.CurrentWeather
import com.example.cloroapp.viewmodel.CloroViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun MeasurementLocation(vm: CloroViewModel, coordinates: Coordinates?, onCapture: (Coordinates?) -> Unit,
                        onBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var loadingWeather by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf<String?>(null) }
    var weatherError by remember(coordinates) { mutableStateOf<String?>(null) }
    var weather by remember(coordinates) { mutableStateOf<CurrentWeather?>(null) }

    fun locate() {
        if (locating) return
        locating = true
        onBusy(true)
        locationError = null
        scope.launch {
            try { onCapture(captureLocation(context)) }
            catch (error: CancellationException) { throw error }
            catch (error: Exception) { locationError = error.message ?: "No se pudo obtener la ubicación" }
            finally { locating = false; onBusy(false) }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.hasCloroLocation()) locate() else locationError = "Permiso de ubicación denegado"
    }
    OutlinedButton(enabled = !locating && !loadingWeather && !vm.busy, onClick = {
        if (context.hasCloroLocation()) locate()
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }) { Text(if (locating) "Obteniendo ubicación…" else "Capturar ubicación opcional") }
    locationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (coordinates != null) {
        Text("${coordinates.label()} · ${date(coordinates.capturedAt)}")
        TextButton(enabled = !locating && !loadingWeather && !vm.busy, onClick = { onCapture(null) }) { Text("Quitar ubicación") }
        OutlinedButton(enabled = !locating && !loadingWeather, onClick = {
            loadingWeather = true
            weatherError = null
            scope.launch {
                weather = null
                try { weather = vm.weather(coordinates) }
                catch (error: CancellationException) { throw error }
                catch (error: IllegalArgumentException) { weatherError = error.message }
                catch (error: Exception) { weatherError = "Clima no disponible. Puede guardar la medición y reintentar más tarde." }
                finally { loadingWeather = false }
            }
        }) { Text(if (loadingWeather) "Consultando…" else "Consultar clima de esta ubicación") }
        weather?.let {
            Text("${it.condition()} · ${it.temperature_2m} °C · Humedad ${it.relative_humidity_2m}%")
            Text("Precipitación ${it.precipitation} mm · Actualizado ${it.time?.replace('T', ' ')} · Open-Meteo")
        }
        weatherError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
