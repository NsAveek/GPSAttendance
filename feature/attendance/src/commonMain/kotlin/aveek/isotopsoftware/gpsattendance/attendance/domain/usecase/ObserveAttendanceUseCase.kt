package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** The signed-in user's check-ins, newest first; empty when nobody is signed in. */
class ObserveAttendanceUseCase(
    private val sessionStore: SessionStore,
    private val attendanceRepository: AttendanceRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<List<AttendanceRecord>> =
        sessionStore.currentUser.flatMapLatest { user ->
            if (user == null) flowOf(emptyList()) else attendanceRepository.records(user.id)
        }
}
