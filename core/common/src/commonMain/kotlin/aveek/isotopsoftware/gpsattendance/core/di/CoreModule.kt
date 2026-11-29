package aveek.isotopsoftware.gpsattendance.core.di

import aveek.isotopsoftware.gpsattendance.core.session.InMemorySessionStore
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.SystemAppClock
import org.koin.dsl.module

/** App-wide singletons shared by every feature. Platform storage comes from platformModule. */
val coreModule = module {
    single<SessionStore> { InMemorySessionStore() }
    single<AppClock> { SystemAppClock }
    factory { ObserveSignedInUserUseCase(get()) }
}
