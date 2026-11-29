package aveek.isotopsoftware.gpsattendance.attendance.domain.model

import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint

/** An office and the radius around it inside which a check-in counts. */
data class Office(
    val id: String,
    val name: String,
    val location: GeoPoint,
    val radiusMeters: Double,
)

/** One recorded check-in. */
data class AttendanceRecord(
    val id: String,
    val userId: String,
    val officeName: String,
    val checkedInAtMillis: Long,
    val distanceMeters: Double,
)
