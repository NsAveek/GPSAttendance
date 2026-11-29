package aveek.isotopsoftware.gpsattendance.attendance.domain.model

import aveek.isotopsoftware.gpsattendance.core.result.AppError

sealed interface CheckInError : AppError {
    data object NotSignedIn : CheckInError

    /** No fingerprint / Face ID / screen-lock confirmation, or it is too old. */
    data object IdentityNotConfirmed : CheckInError
    data object AlreadyCheckedInToday : CheckInError
    data object LocationPermissionDenied : CheckInError
    data object LocationUnavailable : CheckInError
    data object PreciseLocationRequired : CheckInError
    data class LocationTooImprecise(val accuracyMeters: Double, val radiusMeters: Double) : CheckInError
    data object LocationServicesOff : CheckInError
    data object MockLocationDetected : CheckInError
    data class OutsideOffice(val distanceMeters: Double, val radiusMeters: Double) : CheckInError
}
