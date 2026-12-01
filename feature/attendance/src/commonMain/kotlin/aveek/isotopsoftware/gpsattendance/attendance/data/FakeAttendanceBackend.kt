package aveek.isotopsoftware.gpsattendance.attendance.data

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOutRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckOutRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Fake backend for offices and attendance, until a real backend exists.
 *
 * PLACEHOLDER: replace these with your company's offices (latitude and longitude, for example from
 * Google Maps). The radius and working hours come from the backend with each office; here every
 * office uses 100 m and 9:00–18:00 (the defaults on [Office]).
 */
object OfficeConfig {
    val offices = listOf(
        Office("head-office", "Head Office", GeoPoint(latitude = 3.1299, longitude = 101.6271), radiusMeters = 100.0),
        Office("klcc", "KLCC Branch", GeoPoint(latitude = 3.1579, longitude = 101.7116), radiusMeters = 100.0),
        Office("cyberjaya", "Cyberjaya Hub", GeoPoint(latitude = 2.9213, longitude = 101.6559), radiusMeters = 100.0),
    )
}

/**
 * Keeps every check-in and check-out in memory, the way the backend will store them, so they are
 * cleared when the app restarts.
 */
class InMemoryAttendanceRepository : AttendanceRepository {
    private val allRecords = MutableStateFlow<List<AttendanceRecord>>(emptyList())

    override fun records(userId: String): Flow<List<AttendanceRecord>> =
        allRecords.map { all -> all.filter { it.userId == userId }.sortedByDescending { it.checkedInAtMillis } }

    override suspend fun checkIn(request: CheckInRequest): AttendanceRecord {
        val record = AttendanceRecord(
            id = "${request.userId}-${request.checkIn.atMillis}",
            userId = request.userId,
            office = request.office,
            checkIn = request.checkIn,
        )
        allRecords.update { it + record }
        return record
    }

    override suspend fun checkOut(request: CheckOutRequest): AttendanceRecord =
        updateRecord(request.userId, request.recordId) { record ->
            check(!record.isCheckedOut) { "Record ${record.id} is already checked out" }
            record.copy(checkOut = request.checkOut)
        }

    override suspend fun recordPresence(request: PresenceRequest): AttendanceRecord =
        updateRecord(request.userId, request.recordId) { record ->
            check(!record.isCheckedOut) { "Record ${record.id} is already checked out" }
            record.copy(presence = record.presence + request.event)
        }

    override suspend fun autoCheckOut(request: AutoCheckOutRequest): AttendanceRecord =
        updateRecord(request.userId, request.recordId) { record ->
            check(!record.isCheckedOut) { "Record ${record.id} is already checked out" }
            record.copy(autoCheckOut = request.autoCheckOut)
        }

    private fun updateRecord(userId: String, recordId: String, change: (AttendanceRecord) -> AttendanceRecord): AttendanceRecord {
        var updated: AttendanceRecord? = null
        allRecords.update { all ->
            all.map { record ->
                if (record.id == recordId && record.userId == userId) change(record).also { updated = it } else record
            }
        }
        return requireNotNull(updated) { "No record $recordId for user $userId" }
    }
}
