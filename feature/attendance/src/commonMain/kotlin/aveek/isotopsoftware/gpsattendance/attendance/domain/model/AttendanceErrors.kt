package aveek.isotopsoftware.gpsattendance.attendance.domain.model

import aveek.isotopsoftware.gpsattendance.core.result.AppError

/** Why checking the office, checking in or checking out didn't work. */
sealed interface AttendanceError : AppError {
    data object NotSignedIn : AttendanceError

    /** The list of offices couldn't be loaded from the backend. */
    data object OfficesUnavailable : AttendanceError

    /** The attendance backend couldn't be reached or refused the request. */
    data object BackendUnavailable : AttendanceError

    /** The employee hasn't chosen their office in Settings yet. */
    data object NoOfficeSelected : AttendanceError

    /** No fingerprint / Face ID / screen-lock confirmation, or it is too old. */
    data object IdentityNotConfirmed : AttendanceError
    data object AlreadyCheckedInToday : AttendanceError

    /** Check-out needs a check-in from today (the day resets at midnight). */
    data object NotCheckedInToday : AttendanceError
    data object AlreadyCheckedOutToday : AttendanceError
    data object LocationPermissionDenied : AttendanceError
    data object LocationUnavailable : AttendanceError
    data object PreciseLocationRequired : AttendanceError
    data class LocationTooImprecise(val accuracyMeters: Double, val radiusMeters: Double) : AttendanceError
    data object LocationServicesOff : AttendanceError
    data object MockLocationDetected : AttendanceError
    data class OutsideOffice(val distanceMeters: Double, val radiusMeters: Double) : AttendanceError
}
