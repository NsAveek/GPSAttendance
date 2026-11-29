package aveek.isotopsoftware.gpsattendance

import aveek.isotopsoftware.gpsattendance.di.initKoin

/**
 * Called from Swift as `KoinIosKt.doInitKoinIos(enableNetworkLogs:allowSimulatedLocation:)` when the iOS app starts.
 *
 * @param enableNetworkLogs true only in DEBUG builds.
 * @param allowSimulatedLocation true only in the iOS Simulator, which marks every location as
 * simulated. Real devices always refuse faked locations.
 */
fun initKoinIos(enableNetworkLogs: Boolean, allowSimulatedLocation: Boolean) {
    initKoin(enableNetworkLogs = enableNetworkLogs, allowSimulatedLocation = allowSimulatedLocation)
}
