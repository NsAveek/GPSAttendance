package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.domain.GeoDistance
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.GeoPoint
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeoDistanceTest {

    @Test
    fun samePointIsZeroMetres() {
        val point = GeoPoint(3.1579, 101.7116)
        assertEquals(0.0, GeoDistance.metersBetween(point, point), 0.001)
    }

    @Test
    fun oneThousandthOfADegreeOfLatitudeIsAbout111Metres() {
        val distance = GeoDistance.metersBetween(GeoPoint(3.0, 101.0), GeoPoint(3.001, 101.0))
        assertTrue(abs(distance - 111.2) < 0.5, "was $distance")
    }
}
