package com.giriraj.cabalert

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class VehicleLocationSample(
    val latitude: Double,
    val longitude: Double,
    val timestampMillis: Long,
    val accuracyMeters: Float
)

data class PickupCoordinate(
    val latitude: Double,
    val longitude: Double
)

enum class ProximityState {
    UNAVAILABLE,
    INVALID_COORDINATES,
    FUTURE_TIMESTAMP,
    STALE_LOCATION,
    LOW_ACCURACY,
    OUTSIDE_RADIUS,
    APPROACHING
}

data class ProximityEvaluation(
    val state: ProximityState,
    val distanceMeters: Int? = null,
    val ageMillis: Long? = null
)

/**
 * Pure proximity evaluation for a verified vehicle-location sample and employee pickup.
 * It does not request location permission or fetch coordinates. The caller must supply
 * an authorized vehicle source and the pickup point belonging to the same active trip.
 */
object VehicleProximityEvaluator {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val FUTURE_TOLERANCE_MILLIS = 30_000L

    fun evaluate(
        vehicle: VehicleLocationSample?,
        pickup: PickupCoordinate?,
        nowMillis: Long,
        radiusMeters: Int = 500,
        maxAgeMillis: Long = 120_000L,
        maxAccuracyMeters: Float = 100f
    ): ProximityEvaluation {
        if (vehicle == null || pickup == null) return ProximityEvaluation(ProximityState.UNAVAILABLE)
        if (!validCoordinate(vehicle.latitude, vehicle.longitude) ||
            !validCoordinate(pickup.latitude, pickup.longitude)
        ) return ProximityEvaluation(ProximityState.INVALID_COORDINATES)

        val rawAge = nowMillis - vehicle.timestampMillis
        if (rawAge < -FUTURE_TOLERANCE_MILLIS) {
            return ProximityEvaluation(ProximityState.FUTURE_TIMESTAMP)
        }
        val age = rawAge.coerceAtLeast(0L)
        if (age > maxAgeMillis) {
            return ProximityEvaluation(ProximityState.STALE_LOCATION, ageMillis = age)
        }
        if (!vehicle.accuracyMeters.isFinite() ||
            vehicle.accuracyMeters < 0f ||
            vehicle.accuracyMeters > maxAccuracyMeters
        ) {
            return ProximityEvaluation(ProximityState.LOW_ACCURACY, ageMillis = age)
        }

        val distance = distanceMeters(
            vehicle.latitude, vehicle.longitude,
            pickup.latitude, pickup.longitude
        )
        val state = if (distance <= radiusMeters.coerceAtLeast(1)) {
            ProximityState.APPROACHING
        } else {
            ProximityState.OUTSIDE_RADIUS
        }
        return ProximityEvaluation(state, distance, age)
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val centralAngle = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (EARTH_RADIUS_METERS * centralAngle).toInt()
    }

    private fun validCoordinate(latitude: Double, longitude: Double): Boolean =
        latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0
}
