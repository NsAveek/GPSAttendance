package aveek.isotopsoftware.gpsattendance.di

import aveek.isotopsoftware.gpsattendance.core.location.GeofenceMonitor
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceTransitionHandler
import aveek.isotopsoftware.gpsattendance.core.location.IosGeofenceMonitor
import aveek.isotopsoftware.gpsattendance.core.location.IosLocationProvider
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import aveek.isotopsoftware.gpsattendance.core.storage.UserDefaultsKeyValueStore
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module = module {
    single<KeyValueStore> { UserDefaultsKeyValueStore() }
    single<LocationProvider> { IosLocationProvider() }
    // Created at start: iOS may launch the app in the background just to deliver a region event
    single<GeofenceMonitor>(createdAtStart = true) { IosGeofenceMonitor { get<GeofenceTransitionHandler>() } }
}
