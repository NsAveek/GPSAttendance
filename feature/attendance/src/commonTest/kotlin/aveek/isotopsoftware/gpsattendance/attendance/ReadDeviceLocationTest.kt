package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.LocationPolicy
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ReadDeviceLocationUseCase
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ReadDeviceLocationTest {

    private val simulatedFix = LocationFix(GeoPoint(3.1299, 101.6271), 5.0, isSimulated = true)
    private val provider = object : LocationProvider {
        override suspend fun currentLocation() = AppResult.Success(simulatedFix)
    }

    @Test
    fun simulatedLocationIsRefusedByDefault() = runTest {
        assertEquals(AppResult.Failure(AttendanceError.MockLocationDetected), ReadDeviceLocationUseCase(provider)())
    }

    @Test
    fun simulatorPolicyAcceptsSimulatedLocation() = runTest {
        val read = ReadDeviceLocationUseCase(provider, LocationPolicy(allowSimulatedLocation = true))
        assertEquals(AppResult.Success(simulatedFix), read())
    }
}
