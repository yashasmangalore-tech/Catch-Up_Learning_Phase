package com.example.campusradar

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The hardcoded "prey" location.
 * TODO: replace with a real campus coordinate.
 * Tip: in Google Maps, long-press a spot and tap the coordinates at the top to copy them.
 */
object PreyConfig {
    const val LAT = 12.9716
    const val LON = 77.5946
}

/** Cold (>500 m), Warm (100-500 m), Hot (<100 m) */
enum class Zone(val label: String) {
    COLD("Cold"),
    WARM("Warm"),
    HOT("Hot");

    companion object {
        fun fromDistance(meters: Double): Zone = when {
            meters > 500.0 -> COLD
            meters >= 100.0 -> WARM
            else -> HOT
        }
    }
}

object GeoUtils {
    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Haversine formula: straight-line distance over the Earth's surface, in metres. */
    fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)

        val a = sin(dPhi / 2) * sin(dPhi / 2) +
                cos(phi1) * cos(phi2) * sin(dLambda / 2) * sin(dLambda / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    /** Initial bearing from point 1 to point 2 in degrees: 0 = north, 90 = east, 180 = south, 270 = west. */
    fun bearing(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)

        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    /** Turns degrees into N, NE, E, SE, S, SW, W, NW. */
    fun compassDirection(bearingDeg: Double): String {
        val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = ((bearingDeg + 22.5) / 45.0).toInt() % 8
        return directions[index]
    }
}
