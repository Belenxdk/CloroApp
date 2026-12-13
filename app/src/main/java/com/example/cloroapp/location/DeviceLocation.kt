package com.example.cloroapp.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.example.cloroapp.model.Coordinates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

fun Context.hasCloroLocation() = listOf(
    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
).any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

@SuppressLint("MissingPermission")
suspend fun captureLocation(context: Context): Coordinates = withContext(Dispatchers.Main.immediate) {
    check(context.hasCloroLocation()) { "Permiso de ubicación denegado" }
    val manager = checkNotNull(context.getSystemService(LocationManager::class.java)) { "Dispositivo sin ubicación" }
    val precise = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val providers = buildList {
        if (precise) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.filter { manager.isProviderEnabled(it) }
    check(providers.isNotEmpty()) { "Active la ubicación del dispositivo" }

    withTimeoutOrNull(20_000L) {
        suspendCancellableCoroutine { continuation ->
            val started = System.currentTimeMillis()
            val listener = object : LocationListener {
                override fun onProviderEnabled(provider: String) = Unit

                override fun onProviderDisabled(provider: String) = Unit

                @Deprecated("Compatibilidad con Android anterior a API 30")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                override fun onLocationChanged(location: Location) {
                    if (location.time < started - 5_000 || location.time > System.currentTimeMillis() || !location.hasAccuracy()) return
                    val coordinates = Coordinates(location.latitude, location.longitude,
                        location.accuracy.toDouble(), location.time)
                    if (coordinates.valid() && continuation.isActive) {
                        manager.removeUpdates(this)
                        continuation.resume(coordinates)
                    }
                }
            }
            continuation.invokeOnCancellation { manager.removeUpdates(listener) }
            try {
                providers.forEach {
                    manager.requestLocationUpdates(it, 0L, 0f, listener, Looper.getMainLooper())
                }
                if (!continuation.isActive) manager.removeUpdates(listener)
            } catch (error: RuntimeException) {
                manager.removeUpdates(listener)
                throw error
            }
        }
    } ?: error("Ubicación no disponible. Intente en un lugar con mejor señal.")
}
