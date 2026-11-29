package aveek.isotopsoftware.gpsattendance.attendance.di

import aveek.isotopsoftware.gpsattendance.attendance.data.DevelopmentLocationProvider
import aveek.isotopsoftware.gpsattendance.attendance.data.FakeOfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.data.InMemoryAttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.LocationProvider
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.GetAssignedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceHistoryViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val attendanceModule = module {
    single<OfficeRepository> { FakeOfficeRepository() }
    single<AttendanceRepository> { InMemoryAttendanceRepository() }
    // Stand-in location until real GPS is added
    single<LocationProvider> { DevelopmentLocationProvider() }

    factory { CheckInUseCase(get(), get(), get(), get(), get()) }
    factory { ObserveAttendanceUseCase(get(), get()) }
    factory { GetAssignedOfficeUseCase(get(), get()) }

    // Explicit constructors so the default time zone parameter is used
    viewModel { HomeViewModel(get(), get(), get(), get(), get()) }
    viewModel { AttendanceHistoryViewModel(get()) }
}
