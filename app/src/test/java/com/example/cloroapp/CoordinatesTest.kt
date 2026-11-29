package com.example.cloroapp

import com.example.cloroapp.model.*
import org.junit.Assert.*
import org.junit.Test

class CoordinatesTest {
    @Test fun preservesCaptureAfterOfflineSerialization() {
        val coordinates = Coordinates(-33.4554, -70.6603, 18.3, 120L)
        val snapshot = Snapshot(readings = listOf(Reading("r", "p", 4.0, 140, coordinates = coordinates)))
        assertEquals(snapshot, Codec.decode(Codec.encode(snapshot)))
        assertTrue(coordinates.label().contains("18 m"))
    }

    @Test fun oldSnapshotsStillLoad() {
        val snapshot = Codec.decode("""
            {"points":[{"id":"p","farm":"f","farmName":"Norte","name":"Tanque"}],
             "readings":[{"id":"r","point":"p","value":4,"time":123}]}
        """.trimIndent())
        assertNull(snapshot.readings.single().coordinates)
        assertTrue(snapshot.points.single().active)
    }

    @Test fun rejectsInvalidCoordinatesEvenWhenOtherFieldsAreValid() {
        val coordinates = Coordinates(90.0, -180.0, 0.0, 1L)
        assertTrue(coordinates.valid())
        assertFalse(coordinates.copy(latitude = 90.01).valid())
        assertFalse(coordinates.copy(longitude = -180.01).valid())
        assertFalse(coordinates.copy(accuracy = Double.POSITIVE_INFINITY).valid())
        assertFalse(coordinates.copy(accuracy = -1.0).valid())
        assertFalse(coordinates.copy(capturedAt = 0).valid())
    }
}
