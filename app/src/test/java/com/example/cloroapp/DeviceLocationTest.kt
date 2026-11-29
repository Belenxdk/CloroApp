package com.example.cloroapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.cloroapp.location.captureLocation
import com.example.cloroapp.location.hasCloroLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.*

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceLocationTest {
    @Test fun refusesDeniedPermissionAndDisabledLocationBeforeRegistering() = runTest {
        val context = mock(Context::class.java)
        val manager = mock(LocationManager::class.java)
        `when`(context.getSystemService(LocationManager::class.java)).thenReturn(manager)
        val main = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(main)
        try {
            mockStatic(ContextCompat::class.java).use { permissions ->
                permissions.`when`<Int> { ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) }
                    .thenReturn(PackageManager.PERMISSION_DENIED)
                permissions.`when`<Int> { ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) }
                    .thenReturn(PackageManager.PERMISSION_DENIED, PackageManager.PERMISSION_DENIED, PackageManager.PERMISSION_GRANTED)
                assertFalse(context.hasCloroLocation())
                assertEquals("Permiso de ubicación denegado", runCatching { captureLocation(context) }.exceptionOrNull()?.message)
                assertEquals("Active la ubicación del dispositivo", runCatching { captureLocation(context) }.exceptionOrNull()?.message)
                verify(manager).isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                verifyNoMoreInteractions(manager)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun mapsFreshFixToCoordinatesAndUnregistersListener() = runTest {
        val context = mock(Context::class.java)
        val manager = mock(LocationManager::class.java)
        val looper = mock(Looper::class.java)
        val main = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(main)
        try {
            mockStatic(Looper::class.java).use { platform ->
                platform.`when`<Looper> { Looper.getMainLooper() }.thenReturn(looper)
                mockStatic(ContextCompat::class.java).use { permissions ->
                    permissions.`when`<Int> { ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) }
                        .thenReturn(PackageManager.PERMISSION_GRANTED)
                    `when`(context.getSystemService(LocationManager::class.java)).thenReturn(manager)
                    `when`(manager.isProviderEnabled(LocationManager.GPS_PROVIDER)).thenReturn(true)
                    val task = async { captureLocation(context) }
                    runCurrent()
                    val listener = ArgumentCaptor.forClass(LocationListener::class.java)
                    verify(manager).requestLocationUpdates(eq(LocationManager.GPS_PROVIDER), eq(0L), eq(0f), listener.capture(), eq(looper))
                    val fix = mock(Location::class.java)
                    val time = System.currentTimeMillis()
                    `when`(fix.time).thenReturn(time - 90_000, time)
                    `when`(fix.hasAccuracy()).thenReturn(true)
                    `when`(fix.latitude).thenReturn(-33.45)
                    `when`(fix.longitude).thenReturn(-70.66)
                    `when`(fix.accuracy).thenReturn(14f)
                    listener.value.onLocationChanged(fix)
                    assertFalse(task.isCompleted)
                    listener.value.onLocationChanged(fix)
                    val coordinates = task.await()
                    assertEquals(-33.45, coordinates.latitude, 0.00001)
                    assertEquals(-70.66, coordinates.longitude, 0.00001)
                    assertEquals(14.0, coordinates.accuracy, 0.0)
                    assertEquals(time, coordinates.capturedAt)
                    verify(manager).removeUpdates(listener.value)
                }
            }
        } finally {
            Dispatchers.resetMain()
        }
    }
}
