package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore

/** The signed-in employee's office (and its check-in radius), or null when signed out. */
class GetAssignedOfficeUseCase(
    private val sessionStore: SessionStore,
    private val officeRepository: OfficeRepository,
) {
    suspend operator fun invoke(): Office? =
        sessionStore.currentUser.value?.let { officeRepository.assignedOffice(it.id) }
}
