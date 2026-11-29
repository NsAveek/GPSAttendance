package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** The offices an employee can choose from. */
class GetOfficesUseCase(private val officeRepository: OfficeRepository) {
    suspend operator fun invoke(): AppResult<List<Office>, AttendanceError> =
        try {
            AppResult.Success(officeRepository.offices())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The backend call failed (network, server); the picker offers Try again
            AppResult.Failure(AttendanceError.OfficesUnavailable)
        }
}

/** The signed-in employee's chosen office; null until chosen or when signed out. */
class ObserveSelectedOfficeUseCase(
    private val sessionStore: SessionStore,
    private val officeRepository: OfficeRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<Office?> =
        sessionStore.currentUser.flatMapLatest { user ->
            if (user == null) flowOf(null) else officeRepository.selectedOffice(user.id)
        }
}

/** Saves the office (and its location) that the signed-in employee checks in at. */
class SelectOfficeUseCase(
    private val sessionStore: SessionStore,
    private val officeRepository: OfficeRepository,
) {
    suspend operator fun invoke(office: Office): AppResult<Office, AttendanceError> {
        val user = sessionStore.currentUser.value
            ?: return AppResult.Failure(AttendanceError.NotSignedIn)
        officeRepository.selectOffice(user.id, office)
        return AppResult.Success(office)
    }
}
