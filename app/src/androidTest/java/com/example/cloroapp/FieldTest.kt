package com.example.cloroapp

import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.example.cloroapp.model.*
import com.example.cloroapp.notifications.AlertNotifier
import com.example.cloroapp.repository.CloroRepository
import com.example.cloroapp.ui.screens.saveEvidence
import java.io.File
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class FieldTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun loginValidatesEachField() {
        compose.onNodeWithText("Ingresar").performScrollTo().performClick()
        compose.onAllNodesWithText("Campo obligatorio").assertCountEquals(2)
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("mail")
        compose.onNodeWithText("Use nombre@empresa.cl").assertExists()
    }

    @Test fun privatePhotoAndProviderRoundTrip() {
        val app = compose.activity
        val cache = File(app.cacheDir, "camera").apply { mkdirs() }
        val photo = File.createTempFile("camera-", ".jpg",cache)
        val folder = File(app.filesDir,"test-${UUID.randomUUID()}")
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.evidence",photo)
        assertEquals("content",uri.scheme)
        try {
            val source = Bitmap.createBitmap(1800, 1200, Bitmap.Config.ARGB_8888)
            app.contentResolver.openOutputStream(uri)!!.use {
                assertTrue(source.compress(Bitmap.CompressFormat.JPEG,95,it))
            }
            source.recycle()
            saveEvidence(photo, folder)
            val target = File(folder,photo.name)
            assertTrue(target.length() in 4..2_000_000)
            val saved = BitmapFactory.decodeFile(target.path)
            assertEquals(1400,saved.width)
            saved.recycle()
        } finally {
            photo.delete()
            File(folder,photo.name).delete()
            folder.delete()
        }
    }

    @Test fun actualPreferencesRestorePendingMeasurement() {
        val app = compose.activity
        val store = "test-${UUID.randomUUID()}"
        val prefs = app.getSharedPreferences(store,0)
        val defaults = CloroRepository(app).defaults()
        try {
            val first = CloroRepository(prefs, defaults).apply { demo=false;owner="qa" }
            val delta = Snapshot(readings=listOf(Reading("m1","P01",3.8,1)))
            first.commit(delta,JSONObject().put("id","test"))
            val second = CloroRepository(prefs, defaults).apply { owner="qa" }
            assertEquals(delta,second.load())
            assertEquals(1,second.pending().size)
            second.owner="other"
            assertTrue(second.pending().isEmpty())
        } finally {
            app.deleteSharedPreferences(store)
        }
    }

    @Test fun notificationsUseAChannelAndReplaceTheSameIncident() {
        val app = compose.activity
        if (Build.VERSION.SDK_INT >= 33) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(app.packageName,android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val manager=app.getSystemService(NotificationManager::class.java)
        val notifier=AlertNotifier(app)
        try {
            repeat(2) { notifier.show("test-incident", "Prueba", "P01") }
            compose.waitUntil(5000) { manager.activeNotifications.any { it.tag=="test-incident" } }
            val alert = manager.activeNotifications.single { it.tag=="test-incident" }.notification
            assertNotNull(alert.contentIntent)
            if(Build.VERSION.SDK_INT>=26) assertEquals("cloro_alerts",alert.channelId)
        } finally { manager.cancel("test-incident",1) }
    }
}
