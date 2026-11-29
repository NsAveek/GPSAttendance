package aveek.isotopsoftware.gpsattendance.attendance.domain.model

import aveek.isotopsoftware.gpsattendance.core.result.AppError

sealed interface LocationError : AppError {
    data object PermissionDenied : LocationError
    data object Unavailable : LocationError
}

sealed interface CheckInError : AppError {
    data object NotSignedIn : CheckInError
    data object AlreadyCheckedInToday : CheckInError
    data object LocationPermissionDenied : CheckInError
    data object LocationUnavailable : CheckInError
    data class OutsideOffice(val distanceMeters: Double, val radiusMeters: Double) : CheckInError
}
