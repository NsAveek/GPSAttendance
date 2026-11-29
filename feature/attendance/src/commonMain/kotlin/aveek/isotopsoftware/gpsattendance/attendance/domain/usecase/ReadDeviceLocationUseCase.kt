package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.LocationPolicy
import aveek.isotopsoftware.gpsattendance.core.location.LocationError
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.result.AppResult

/**
 * One genuine (not mocked) location fix from the device, for check-in and check-out alike.
 * Simulated fixes are refused unless [LocationPolicy] allows them (iOS Simulator only).
 */
class ReadDeviceLocationUseCase(
    private val locationProvider: LocationProvider,
    private val policy: LocationPolicy = LocationPolicy(),
) {
    suspend operator fun invoke(): AppResult<LocationFix, AttendanceError> {
        val fix = when (val result = locationProvider.currentLocation()) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return AppResult.Failure(
                when (result.error) {
                    LocationError.PermissionDenied -> AttendanceError.LocationPermissionDenied
                    LocationError.ApproximateOnly -> AttendanceError.PreciseLocationRequired
                    LocationError.ServicesDisabled -> AttendanceError.LocationServicesOff
                    LocationError.Unavailable -> AttendanceError.LocationUnavailable
                }
            )
        }
        // A faked position can't prove where the employee is
        if (fix.isSimulated && !policy.allowSimulatedLocation) {
            return AppResult.Failure(AttendanceError.MockLocationDetected)
        }
        return AppResult.Success(fix)
    }
}
