package aveek.isotopsoftware.gpsattendance.attendance.domain.model

import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint

/** An office and the radius around it inside which a check-in counts. */
data class Office(
    val id: String,
    val name: String,
    val location: GeoPoint,
    val radiusMeters: Double,
)

/** A check-in or a check-out: when it happened and where the device was. */
data class AttendanceEvent(
    val atMillis: Long,
    val location: GeoPoint,
    val accuracyMeters: Double?,
    /** Distance from the office's location. */
    val distanceMeters: Double,
)

/** One working day as the backend stores it: the office, the check-in and, later, the check-out. */
data class AttendanceRecord(
    val id: String,
    val userId: String,
    val office: Office,
    val checkIn: AttendanceEvent,
    val checkOut: AttendanceEvent? = null,
) {
    val checkedInAtMillis: Long get() = checkIn.atMillis
    val isCheckedOut: Boolean get() = checkOut != null
}

/** Sent to the backend when the employee taps Attend: their chosen office and where they are. */
data class CheckInRequest(
    val userId: String,
    val office: Office,
    val checkIn: AttendanceEvent,
)

/** Sent to the backend when the employee checks out of today's record. */
data class CheckOutRequest(
    val userId: String,
    val recordId: String,
    val checkOut: AttendanceEvent,
)
