package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.attendance.di.attendanceModule
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.LocationPolicy
import aveek.isotopsoftware.gpsattendance.core.di.coreModule
import aveek.isotopsoftware.gpsattendance.profile.di.profileModule
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

/**
 * Starts Koin with the shared modules plus this platform's bindings.
 * Platforms add only platform things (Android context, logger) in [appDeclaration].
 * @param enableNetworkLogs pass true only in debug builds.
 * @param allowSimulatedLocation pass true only when running in the iOS Simulator.
 */
fun initKoin(
    enableNetworkLogs: Boolean = false,
    allowSimulatedLocation: Boolean = false,
    appDeclaration: KoinAppDeclaration = {},
) = org.koin.core.context.startKoin {
    appDeclaration()
    modules(appModule(enableNetworkLogs) + platformModule() + module {
        single { LocationPolicy(allowSimulatedLocation = allowSimulatedLocation) }
    })
}

/** Every shared module, in one place, so Android and iOS start the same graph. */
fun appModule(enableNetworkLogs: Boolean = false): List<Module> = listOf(
    coreModule,
    networkModule(enableNetworkLogs),
    authModule,
    attendanceModule,
    profileModule,
)

/** Platform storage and other platform-only bindings. */
expect fun platformModule(): Module
