package aveek.isotopsoftware.gpsattendance.core.location

import aveek.isotopsoftware.gpsattendance.core.time.SystemAppClock
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.CoreLocation.CLCircularRegion
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.CLRegion
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.darwin.NSObject

/**
 * Watches the office with CoreLocation region monitoring, which needs "Always" location access.
 * iOS delivers exits and entries even when the app isn't running, by launching it in the
 * background: create this when the app starts (Koin `createdAtStart`) so its delegate is ready.
 */
@OptIn(ExperimentalForeignApi::class)
class IosGeofenceMonitor(
    private val handler: () -> GeofenceTransitionHandler,
) : NSObject(), CLLocationManagerDelegateProtocol, GeofenceMonitor {

    private val manager = CLLocationManager().also { it.delegate = this }

    // Lives as long as the app: the monitor is a singleton created at start
    private val scope = MainScope()

    override fun hasBackgroundPermission(): Boolean =
        manager.authorizationStatus == kCLAuthorizationStatusAuthorizedAlways

    override suspend fun start(region: GeoRegion): GeofenceProblem? = withContext(Dispatchers.Main) {
        if (!hasBackgroundPermission()) return@withContext GeofenceProblem.BACKGROUND_PERMISSION_MISSING
        if (!CLLocationManager.locationServicesEnabled()) return@withContext GeofenceProblem.UNAVAILABLE
        stopAll()
        val circle = CLCircularRegion(
            center = CLLocationCoordinate2DMake(region.center.latitude, region.center.longitude),
            radius = minOf(region.radiusMeters, manager.maximumRegionMonitoringDistance),
            identifier = region.id,
        )
        circle.notifyOnEntry = true
        circle.notifyOnExit = true
        manager.startMonitoringForRegion(circle)
        null
    }

    override suspend fun stop() = withContext(Dispatchers.Main) { stopAll() }

    private fun stopAll() {
        manager.monitoredRegions.forEach { region -> (region as? CLRegion)?.let { manager.stopMonitoringForRegion(it) } }
    }

    @ObjCSignatureOverride
    override fun locationManager(manager: CLLocationManager, didEnterRegion: CLRegion) {
        deliver(didEnterRegion.identifier, RegionTransition.ENTERED)
    }

    @ObjCSignatureOverride
    override fun locationManager(manager: CLLocationManager, didExitRegion: CLRegion) {
        deliver(didExitRegion.identifier, RegionTransition.EXITED)
    }

    private fun deliver(regionId: String, transition: RegionTransition) {
        val atMillis = SystemAppClock.nowMillis()
        scope.launch {
            try {
                handler().onTransition(regionId, transition, atMillis)
            } catch (e: Exception) {
                // A failed save must not crash the app; the end-of-day rule still closes the day
            }
        }
    }
}
