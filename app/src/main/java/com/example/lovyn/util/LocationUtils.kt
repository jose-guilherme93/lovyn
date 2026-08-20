package com.example.lovyn.util

import android.location.Location
import com.example.lovyn.data.model.MovementState
import java.util.Locale
import kotlin.math.*

object LocationUtils {
    /**
     * Detects movement state based on distance and time delta.
     */
    fun detectMovementState(distanceMeters: Double, timeDeltaMillis: Long): MovementState {
        if (timeDeltaMillis <= 0) return MovementState.STATIONARY
        
        val speedMetersPerSecond = distanceMeters / (timeDeltaMillis / 1000.0)
        val speedKmH = speedMetersPerSecond * 3.6

        return when {
            speedKmH < 1.0 -> MovementState.STATIONARY
            speedKmH < 15.0 -> MovementState.WALKING
            else -> MovementState.DRIVING
        }
    }

    /**
     * Calculates the distance between two points in meters using the Haversine formula.
     */
    fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371e3 // Earth's radius in meters
        val phi1 = lat1 * PI / 180
        val phi2 = lat2 * PI / 180
        val deltaPhi = (lat2 - lat1) * PI / 180
        val deltaLambda = (lon2 - lon1) * PI / 180

        val a = sin(deltaPhi / 2) * sin(deltaPhi / 2) +
                cos(phi1) * cos(phi2) *
                sin(deltaLambda / 2) * sin(deltaLambda / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return r * c
    }

    /**
     * Formats distance in a human-readable way (meters or kilometers).
     */
    fun formatDistance(distanceMeters: Double): String {
        return if (distanceMeters < 1000) {
            String.format(Locale.getDefault(), "%.0f m", distanceMeters)
        } else {
            String.format(Locale.getDefault(), "%.1f km", distanceMeters / 1000.0)
        }
    }

    /**
     * Checks if a point (lat1, lon1) is within a certain radius of another point (lat2, lon2).
     */
    fun isPointInRadius(lat1: Double, lon1: Double, lat2: Double, lon2: Double, radiusMeters: Double): Boolean {
        if (lat1 == 0.0 && lon1 == 0.0) return false
        val distance = calculateDistance(lat1, lon1, lat2, lon2)
        return distance <= radiusMeters
    }
}
