package aveek.isotopsoftware.gpsattendance.attendance.di

import aveek.isotopsoftware.gpsattendance.attendance.data.FakeOfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.data.InMemoryAttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOfficeProximityUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.GetAssignedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceHistoryViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val attendanceModule = module {
    single<OfficeRepository> { FakeOfficeRepository() }
    single<AttendanceRepository> { InMemoryAttendanceRepository() }
    // LocationProvider (device GPS) comes from the platform module

    factory { CheckOfficeProximityUseCase(get(), get(), get()) }
    factory { CheckInUseCase(get(), get(), get(), get()) }
    factory { ObserveAttendanceUseCase(get(), get()) }
    factory { GetAssignedOfficeUseCase(get(), get()) }

    // Explicit constructors so the default time zone parameter is used
    viewModel { HomeViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { AttendanceHistoryViewModel(get()) }
}
