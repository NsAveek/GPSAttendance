package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.core.location.AndroidGeofenceMonitor
import aveek.isotopsoftware.gpsattendance.core.location.AndroidLocationProvider
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceMonitor
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import aveek.isotopsoftware.gpsattendance.core.storage.SharedPreferencesKeyValueStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single<KeyValueStore> { SharedPreferencesKeyValueStore(androidContext()) }
    single<LocationProvider> { AndroidLocationProvider(androidContext()) }
    single<GeofenceMonitor> { AndroidGeofenceMonitor(androidContext()) }
}
