package aveek.isotopsoftware.gpsattendance.di

import org.koin.dsl.module

/**
 * Network bindings shared by every feature: one [ApiService] (and so one HttpClient) for the app.
 * @param enableLogging pass true only in debug builds.
 */
fun networkModule(enableLogging: Boolean = false) = module {
    single { ApiService(enableLogging = enableLogging) }
}
