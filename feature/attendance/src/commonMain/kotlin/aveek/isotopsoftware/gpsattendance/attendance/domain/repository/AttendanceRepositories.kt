package aveek.isotopsoftware.gpsattendance.attendance.domain.repository

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.GeoPoint
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.LocationError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import kotlinx.coroutines.flow.Flow

interface OfficeRepository {
    suspend fun assignedOffice(userId: String): Office
}

interface AttendanceRepository {
    /** The user's check-ins, newest first. */
    fun records(userId: String): Flow<List<AttendanceRecord>>
    suspend fun save(record: AttendanceRecord)
}

/** The device's current position. Real GPS (Android and iOS) replaces the stand-in next. */
interface LocationProvider {
    suspend fun currentLocation(): AppResult<GeoPoint, LocationError>
}
