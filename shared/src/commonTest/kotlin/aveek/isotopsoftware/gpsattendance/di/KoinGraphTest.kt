package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.domain.repository.AuthRepo
import aveek.isotopsoftware.gpsattendance.domain.usecases.AuthenticationUseCase
import aveek.isotopsoftware.gpsattendance.viewmodel.AuthenticationViewModel
import org.koin.core.context.stopKoin
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertSame

/** Starts the same graph Android and iOS start, and checks every shared binding resolves. */
class KoinGraphTest {

    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun sharedGraphResolves() {
        val koin = initKoin().koin
        koin.get<AuthenticationUseCase>()
        koin.get<AuthenticationViewModel>()
        // The HTTP client is shared: one ApiService for the whole app
        assertSame(koin.get<ApiService>(), koin.get<ApiService>())
        assertSame(koin.get<AuthRepo>(), koin.get<AuthRepo>())
    }
}
