package aveek.isotopsoftware.gpsattendance.profile.di

import aveek.isotopsoftware.gpsattendance.profile.data.KeyValueClockStyleRepository
import aveek.isotopsoftware.gpsattendance.profile.data.KeyValueThemeRepository
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyleRepository
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveClockStyleUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SetClockStyleUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SetThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SignOutUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeRepository
import aveek.isotopsoftware.gpsattendance.profile.presentation.AppViewModel
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** KeyValueStore comes from the platform module (SharedPreferences / NSUserDefaults). */
val profileModule = module {
    single<ThemeRepository> { KeyValueThemeRepository(get()) }
    single<ClockStyleRepository> { KeyValueClockStyleRepository(get()) }
    factory { ObserveClockStyleUseCase(get()) }
    factory { SetClockStyleUseCase(get()) }
    factory { ObserveThemeModeUseCase(get()) }
    factory { SetThemeModeUseCase(get()) }
    factory { SignOutUseCase(get()) }
    viewModelOf(::ProfileViewModel)
    viewModelOf(::AppViewModel)
}
