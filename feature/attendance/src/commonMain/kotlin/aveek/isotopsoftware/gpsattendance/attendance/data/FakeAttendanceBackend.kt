package aveek.isotopsoftware.gpsattendance.attendance.data

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Fake backend for the office and attendance records, until a real backend exists.
 *
 * PLACEHOLDER: replace these coordinates with your office's latitude and longitude
 * (for example from Google Maps). The 100 m radius is the check-in rule.
 */
object OfficeConfig {
    val placeholderOffice = Office(
        id = "head-office",
        name = "Head Office",
        location = GeoPoint(latitude = 3.1579, longitude = 101.7116),
        radiusMeters = 100.0,
    )
}

class FakeOfficeRepository : OfficeRepository {
    override suspend fun assignedOffice(userId: String): Office = OfficeConfig.placeholderOffice
}

/** Keeps records in memory, so they are cleared when the app restarts. */
class InMemoryAttendanceRepository : AttendanceRepository {
    private val recordsByUser = MutableStateFlow<Map<String, List<AttendanceRecord>>>(emptyMap())

    override fun records(userId: String): Flow<List<AttendanceRecord>> =
        recordsByUser.map { all -> all[userId].orEmpty().sortedByDescending { it.checkedInAtMillis } }

    override suspend fun save(record: AttendanceRecord) {
        recordsByUser.update { all -> all + (record.userId to (all[record.userId].orEmpty() + record)) }
    }
}
