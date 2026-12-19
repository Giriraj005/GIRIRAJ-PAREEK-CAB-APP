package com.giriraj.cabalert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleProximityEvaluatorTest {
    private val pickup = PickupCoordinate(26.9124, 75.7873)
    private val now = 1_000_000L

    private fun vehicle(
        latitude: Double = 26.9130,
        longitude: Double = 75.7873,
        timestamp: Long = now - 10_000,
        accuracy: Float = 20f
    ) = VehicleLocationSample(latitude, longitude, timestamp, accuracy)

    @Test fun detectsVehicleInsideConfiguredRadius() {
        val result = VehicleProximityEvaluator.evaluate(vehicle(), pickup, now)
        assertEquals(ProximityState.APPROACHING, result.state)
        assertNotNull(result.distanceMeters)
        assertEquals(true, result.distanceMeters!! <= 500)
    }

    @Test fun rejectsVehicleOutsideRadius() {
        val result = VehicleProximityEvaluator.evaluate(
            vehicle(latitude = 26.94), pickup, now, radiusMeters = 500
        )
        assertEquals(ProximityState.OUTSIDE_RADIUS, result.state)
        assertNotNull(result.distanceMeters)
    }

    @Test fun marksOldLocationAsStale() {
        val result = VehicleProximityEvaluator.evaluate(
            vehicle(timestamp = now - 121_000), pickup, now
        )
        assertEquals(ProximityState.STALE_LOCATION, result.state)
        assertEquals(121_000L, result.ageMillis)
        assertNull(result.distanceMeters)
    }

    @Test fun rejectsPoorAccuracy() {
        val result = VehicleProximityEvaluator.evaluate(
            vehicle(accuracy = 150f), pickup, now
        )
        assertEquals(ProximityState.LOW_ACCURACY, result.state)
    }

    @Test fun rejectsInvalidCoordinates() {
        val result = VehicleProximityEvaluator.evaluate(
            vehicle(latitude = 91.0), pickup, now
        )
        assertEquals(ProximityState.INVALID_COORDINATES, result.state)
    }

    @Test fun rejectsUnexpectedFutureTimestamp() {
        val result = VehicleProximityEvaluator.evaluate(
            vehicle(timestamp = now + 60_000), pickup, now
        )
        assertEquals(ProximityState.FUTURE_TIMESTAMP, result.state)
    }

    @Test fun reportsMissingVehicleOrPickupAsUnavailable() {
        assertEquals(
            ProximityState.UNAVAILABLE,
            VehicleProximityEvaluator.evaluate(null, pickup, now).state
        )
        assertEquals(
            ProximityState.UNAVAILABLE,
            VehicleProximityEvaluator.evaluate(vehicle(), null, now).state
        )
    }

    @Test fun computesZeroDistanceForSameCoordinates() {
        assertEquals(
            0,
            VehicleProximityEvaluator.distanceMeters(26.9, 75.8, 26.9, 75.8)
        )
    }
}
