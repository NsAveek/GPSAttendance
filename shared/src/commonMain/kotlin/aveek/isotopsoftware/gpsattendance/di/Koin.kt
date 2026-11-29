package aveek.isotopsoftware.gpsattendance.di

import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration

/**
 * Starts Koin with the shared modules. Platforms add only platform bindings in [appDeclaration].
 * @param enableNetworkLogs pass true only in debug builds.
 */
fun initKoin(
    enableNetworkLogs: Boolean = false,
    appDeclaration: KoinAppDeclaration = {},
) = org.koin.core.context.startKoin {
    appDeclaration()
    modules(appModule(enableNetworkLogs))
}

/** Every shared module, in one place, so Android and iOS start the same graph. */
fun appModule(enableNetworkLogs: Boolean = false): List<Module> =
    listOf(networkModule(enableNetworkLogs), authModule)
