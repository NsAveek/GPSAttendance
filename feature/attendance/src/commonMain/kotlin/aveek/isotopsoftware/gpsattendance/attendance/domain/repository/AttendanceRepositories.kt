package aveek.isotopsoftware.gpsattendance.attendance.domain.repository

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOutRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckOutRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceRequest
import kotlinx.coroutines.flow.Flow

interface OfficeRepository {
    /** The company's offices, from the backend. */
    suspend fun offices(): List<Office>

    /** The office the employee chose in Settings (saved with its location), or null until chosen. */
    fun selectedOffice(userId: String): Flow<Office?>

    suspend fun selectOffice(userId: String, office: Office)
}

/** The attendance backend: keeps every check-in and check-out. */
interface AttendanceRepository {
    /** The user's records, newest first. */
    fun records(userId: String): Flow<List<AttendanceRecord>>

    /** Creates today's record. */
    suspend fun checkIn(request: CheckInRequest): AttendanceRecord

    /** Adds the check-out to an existing record. */
    suspend fun checkOut(request: CheckOutRequest): AttendanceRecord

    /** Adds a "left the office" or "came back" event to an open record. */
    suspend fun recordPresence(request: PresenceRequest): AttendanceRecord

    /** Closes a record that was never checked out. */
    suspend fun autoCheckOut(request: AutoCheckOutRequest): AttendanceRecord
}
