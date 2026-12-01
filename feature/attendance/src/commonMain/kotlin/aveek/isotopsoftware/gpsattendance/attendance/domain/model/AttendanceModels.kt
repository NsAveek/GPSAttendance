package aveek.isotopsoftware.gpsattendance.attendance.domain.model

import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint

/**
 * An office as the backend describes it: where it is, the radius inside which the employee
 * counts as present, and its working hours (minutes after midnight, local time).
 */
data class Office(
    val id: String,
    val name: String,
    val location: GeoPoint,
    val radiusMeters: Double,
    val opensAtMinute: Int = 9 * 60,
    val closesAtMinute: Int = 18 * 60,
)

/** A check-in or a check-out: when it happened and where the device was. */
data class AttendanceEvent(
    val atMillis: Long,
    val location: GeoPoint,
    val accuracyMeters: Double?,
    /** Distance from the office's location. */
    val distanceMeters: Double,
)

enum class PresenceChange { LEFT_OFFICE, RETURNED }

/** The employee left the office radius, or came back into it, after checking in. */
data class PresenceEvent(val atMillis: Long, val change: PresenceChange)

enum class AutoCheckOutReason {
    /** Left the office and hadn't come back by midnight: the day ends when they left. */
    LEFT_AND_DID_NOT_RETURN,

    /** Still at the office at midnight without checking out: the day ends at 23:59. */
    END_OF_DAY,
}

/** A check-out made by the end-of-day rule rather than by the employee. */
data class AutoCheckOut(val atMillis: Long, val reason: AutoCheckOutReason)

/**
 * One working day as the backend stores it: the office, the check-in, every time the employee
 * left and came back, and the check-out (by the employee, or automatic at midnight).
 */
data class AttendanceRecord(
    val id: String,
    val userId: String,
    val office: Office,
    val checkIn: AttendanceEvent,
    val checkOut: AttendanceEvent? = null,
    val presence: List<PresenceEvent> = emptyList(),
    val autoCheckOut: AutoCheckOut? = null,
) {
    val checkedInAtMillis: Long get() = checkIn.atMillis

    /** When the day ended: the employee's check-out or the automatic one. */
    val checkedOutAtMillis: Long? get() = checkOut?.atMillis ?: autoCheckOut?.atMillis
    val isCheckedOut: Boolean get() = checkedOutAtMillis != null

    /** Outside the office radius since the last [PresenceEvent]. */
    val isAway: Boolean get() = presence.lastOrNull()?.change == PresenceChange.LEFT_OFFICE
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

/** Sent to the backend when the employee leaves the office radius or comes back. */
data class PresenceRequest(
    val userId: String,
    val recordId: String,
    val event: PresenceEvent,
)

/** Closes a day the employee didn't check out of (normally done by the backend at midnight). */
data class AutoCheckOutRequest(
    val userId: String,
    val recordId: String,
    val autoCheckOut: AutoCheckOut,
)
