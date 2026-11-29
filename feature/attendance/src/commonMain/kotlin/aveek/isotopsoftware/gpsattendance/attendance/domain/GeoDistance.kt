package aveek.isotopsoftware.gpsattendance.attendance.domain

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.GeoPoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Great-circle (haversine) distance, accurate to well under a metre at office scale. */
object GeoDistance {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun metersBetween(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = a.latitude.toRadians()
        val lat2 = b.latitude.toRadians()
        val deltaLat = (b.latitude - a.latitude).toRadians()
        val deltaLon = (b.longitude - a.longitude).toRadians()
        val h = sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(lat1) * cos(lat2) * sin(deltaLon / 2) * sin(deltaLon / 2)
        return 2 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt(1 - h))
    }

    private fun Double.toRadians(): Double = this * PI / 180.0
}
