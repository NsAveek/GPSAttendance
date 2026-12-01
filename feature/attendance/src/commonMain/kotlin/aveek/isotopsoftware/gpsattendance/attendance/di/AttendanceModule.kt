package aveek.isotopsoftware.gpsattendance.attendance.di

import aveek.isotopsoftware.gpsattendance.attendance.data.InMemoryAttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.data.KeyValueOfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.LocationPolicy
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOfficeProximityUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOutUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CloseFinishedDaysUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.RecordPresenceChangeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.SyncPresenceTrackingUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.GetOfficesUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveSelectedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ReadDeviceLocationUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.SelectOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceHistoryViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.DayTimelineViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerViewModel
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceTransitionHandler
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import aveek.isotopsoftware.gpsattendance.attendance.presentation.background.GeofencePresenceHandler

val attendanceModule = module {
    // KeyValueStore and LocationProvider (device GPS) come from the platform module
    single<OfficeRepository> { KeyValueOfficeRepository(get()) }
    single<AttendanceRepository> { InMemoryAttendanceRepository() }

    // The policy is set when Koin starts (see initKoin); strict when nobody sets it
    factory { ReadDeviceLocationUseCase(get(), getOrNull<LocationPolicy>() ?: LocationPolicy()) }
    factory { CheckOfficeProximityUseCase(get(), get(), get()) }
    // Explicit constructors so the default time zone parameter is used
    factory { CheckInUseCase(get(), get(), get(), get()) }
    factory { CheckOutUseCase(get(), get(), get(), get()) }
    factory { ObserveAttendanceUseCase(get(), get()) }
    factory { GetOfficesUseCase(get()) }
    factory { ObserveSelectedOfficeUseCase(get(), get()) }
    factory { SelectOfficeUseCase(get(), get()) }
    factory { RecordPresenceChangeUseCase(get(), get()) }
    factory { CloseFinishedDaysUseCase(get(), get(), get()) }
    // GeofenceMonitor comes from the platform module
    factory { SyncPresenceTrackingUseCase(get(), get(), get(), get()) }
    single<GeofenceTransitionHandler> { GeofencePresenceHandler(get(), get()) }

    viewModel { HomeViewModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { DayTimelineViewModel(get(), get()) }
    viewModel { AttendanceHistoryViewModel(get()) }
    viewModel { OfficePickerViewModel(get(), get(), get()) }
}
