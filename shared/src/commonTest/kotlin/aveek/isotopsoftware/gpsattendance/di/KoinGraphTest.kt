package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceHistoryViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginViewModel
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

/** Starts the shared graph (with in-memory storage) and checks every shared binding resolves. */
class KoinGraphTest {

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun sharedGraphResolves() {
        val koin = startKoin {
            modules(appModule() + module { single<KeyValueStore> { InMemoryKeyValueStore() } })
        }.koin

        koin.get<CheckInUseCase>()
        koin.get<LoginViewModel>()
        koin.get<HomeViewModel>()
        koin.get<AttendanceHistoryViewModel>()
        koin.get<ProfileViewModel>()
        koin.get<AppViewModel>()
        // One session and one HTTP client for the whole app
        assertSame(koin.get<SessionStore>(), koin.get<SessionStore>())
        assertSame(koin.get<ApiService>(), koin.get<ApiService>())
    }
}
