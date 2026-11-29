package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.core.location.IosLocationProvider
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import aveek.isotopsoftware.gpsattendance.core.storage.UserDefaultsKeyValueStore
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single<KeyValueStore> { UserDefaultsKeyValueStore() }
    single<LocationProvider> { IosLocationProvider() }
}
