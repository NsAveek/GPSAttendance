package aveek.isotopsoftware.gpsattendance.core.location

import aveek.isotopsoftware.gpsattendance.core.time.SystemAppClock
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreLocation.CLCircularRegion
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.CLRegion
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.Foundation.NSError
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

    // The region start() is waiting on, and whether iOS accepted it. Main thread only.
    private var pendingStart: Pair<String, CompletableDeferred<Boolean>>? = null

    private fun hasBackgroundPermission(): Boolean =
        manager.authorizationStatus == kCLAuthorizationStatusAuthorizedAlways

    override suspend fun start(region: GeoRegion): GeofenceProblem? {
        // Apple warns against asking this on the main thread
        val servicesOn = withContext(Dispatchers.Default) { CLLocationManager.locationServicesEnabled() }
        return withContext(Dispatchers.Main) { startOnMain(region, servicesOn) }
    }

    private suspend fun startOnMain(region: GeoRegion, servicesOn: Boolean): GeofenceProblem? {
        if (!hasBackgroundPermission()) return GeofenceProblem.BACKGROUND_PERMISSION_MISSING
        if (!servicesOn || !CLLocationManager.isMonitoringAvailableForClass(CLCircularRegion.`class`())) {
            return GeofenceProblem.UNAVAILABLE
        }
        stopAll()
        val circle = CLCircularRegion(
            center = CLLocationCoordinate2DMake(region.center.latitude, region.center.longitude),
            radius = minOf(region.radiusMeters, manager.maximumRegionMonitoringDistance),
            identifier = region.id,
        )
        circle.notifyOnEntry = true
        circle.notifyOnExit = true
        // Like Android, report success only once the OS has accepted the region
        val accepted = CompletableDeferred<Boolean>()
        pendingStart = region.id to accepted
        manager.startMonitoringForRegion(circle)
        // iOS answers within moments; if it hasn't, assume the region is watched rather than
        // telling the employee tracking is off when it may not be
        val ok = withTimeoutOrNull(START_TIMEOUT_MILLIS) { accepted.await() } ?: true
        pendingStart = null
        return if (ok) null else GeofenceProblem.UNAVAILABLE
    }

    override suspend fun stop() = withContext(Dispatchers.Main) { stopAll() }

    private fun stopAll() {
        manager.monitoredRegions.forEach { region -> (region as? CLRegion)?.let { manager.stopMonitoringForRegion(it) } }
    }

    @ObjCSignatureOverride
    override fun locationManager(manager: CLLocationManager, didStartMonitoringForRegion: CLRegion) {
        finishStart(didStartMonitoringForRegion.identifier, accepted = true)
    }

    override fun locationManager(manager: CLLocationManager, monitoringDidFailForRegion: CLRegion?, withError: NSError) {
        // Without a region the failure can't be matched: fail whatever start is waiting
        finishStart(monitoringDidFailForRegion?.identifier ?: pendingStart?.first, accepted = false)
    }

    private fun finishStart(regionId: String?, accepted: Boolean) {
        val (id, result) = pendingStart ?: return
        if (regionId == id) result.complete(accepted)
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

    private companion object {
        const val START_TIMEOUT_MILLIS = 5_000L
    }
}
