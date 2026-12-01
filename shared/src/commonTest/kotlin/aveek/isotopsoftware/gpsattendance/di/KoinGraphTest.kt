package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceHistoryViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.DayTimelineViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerViewModel
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOutUseCase
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginViewModel
import aveek.isotopsoftware.gpsattendance.core.location.GeoRegion
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceMonitor
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceProblem
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceTransitionHandler
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.core.location.LocationError
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import aveek.isotopsoftware.gpsattendance.core.storage.InMemoryKeyValueStore
import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import aveek.isotopsoftware.gpsattendance.profile.presentation.AppViewModel
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileViewModel
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertSame

/** Starts the shared graph (with test platform bindings) and checks every shared binding resolves. */
class KoinGraphTest {

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun sharedGraphResolves() {
        val koin = startKoin {
            modules(
                appModule() + module {
                    single<KeyValueStore> { InMemoryKeyValueStore() }
                    single<GeofenceMonitor> {
                        object : GeofenceMonitor {
                            override fun hasBackgroundPermission() = false
                            override suspend fun start(region: GeoRegion) = GeofenceProblem.BACKGROUND_PERMISSION_MISSING
                            override suspend fun stop() = Unit
                        }
                    }
                    single<LocationProvider> {
                        object : LocationProvider {
                            override suspend fun currentLocation(): AppResult<LocationFix, LocationError> =
                                AppResult.Failure(LocationError.Unavailable)
                        }
                    }
                },
            )
        }.koin

        koin.get<CheckInUseCase>()
        koin.get<LoginViewModel>()
        koin.get<HomeViewModel>()
        koin.get<AttendanceHistoryViewModel>()
        koin.get<OfficePickerViewModel>()
        koin.get<DayTimelineViewModel>()
        koin.get<GeofenceTransitionHandler>()
        koin.get<CheckOutUseCase>()
        koin.get<ProfileViewModel>()
        koin.get<AppViewModel>()
        // One session and one HTTP client for the whole app
        assertSame(koin.get<SessionStore>(), koin.get<SessionStore>())
        assertSame(koin.get<ApiService>(), koin.get<ApiService>())
    }
}
