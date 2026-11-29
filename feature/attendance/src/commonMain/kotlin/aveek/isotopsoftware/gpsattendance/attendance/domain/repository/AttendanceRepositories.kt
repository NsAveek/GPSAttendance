package aveek.isotopsoftware.gpsattendance.attendance.domain.repository

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import kotlinx.coroutines.flow.Flow

interface OfficeRepository {
    suspend fun assignedOffice(userId: String): Office
}

interface AttendanceRepository {
    /** The user's check-ins, newest first. */
    fun records(userId: String): Flow<List<AttendanceRecord>>
    suspend fun save(record: AttendanceRecord)
}
