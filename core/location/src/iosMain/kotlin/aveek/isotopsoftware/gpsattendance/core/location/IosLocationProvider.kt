package aveek.isotopsoftware.gpsattendance.core.location

import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSError
import platform.Foundation.NSTimer
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * One fix from CoreLocation. Asks for "While Using the App" permission the first time
 * (iOS shows its own prompt, with the text from Info.plist). The timeout starts only once the
 * fix is requested, so time spent answering the prompt doesn't count.
 */
class IosLocationProvider : LocationProvider {

    // CLLocationManager holds its delegate weakly, so keep the running request alive here
    private var activeRequest: SingleLocationRequest? = null

    override suspend fun currentLocation(): AppResult<LocationFix, LocationError> =
        withContext(Dispatchers.Main) { requestOnce() }

    private suspend fun requestOnce(): AppResult<LocationFix, LocationError> =
        suspendCancellableCoroutine { continuation ->
            lateinit var request: SingleLocationRequest
            request = SingleLocationRequest { result ->
                if (activeRequest === request) activeRequest = null
                if (continuation.isActive) continuation.resume(result)
            }
            activeRequest = request
            // Cancellation can come from any thread; CLLocationManager must be used on main
            continuation.invokeOnCancellation {
                dispatch_async(dispatch_get_main_queue()) {
                    request.cancel()
                    if (activeRequest === request) activeRequest = null
                }
            }
            request.start()
        }
}

/** Fixes older than this are cached positions, not where the device is now. */
private const val MAX_FIX_AGE_SECONDS = 10.0

@OptIn(ExperimentalForeignApi::class)
private class SingleLocationRequest(
    private val onResult: (AppResult<LocationFix, LocationError>) -> Unit,
) : NSObject(), CLLocationManagerDelegateProtocol {

    private val manager = CLLocationManager()
    private var finished = false
    private var locationRequested = false
    private var timeout: NSTimer? = null

    fun start() {
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyBest
        handleAuthorization()
    }

    fun cancel() {
        finished = true
        stop()
    }

    private fun handleAuthorization() {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> {
                if (!locationRequested) {
                    locationRequested = true
                    // Continuous updates rather than requestLocation(), which may hand back a cached
                    // position: the first fresh fix wins and updates stop in finish()
                    manager.startUpdatingLocation()
                    timeout = NSTimer.scheduledTimerWithTimeInterval(
                        LOCATION_TIMEOUT_MILLIS / 1000.0,
                        repeats = false,
                    ) { _ -> finish(AppResult.Failure(LocationError.Unavailable)) }
                }
            }
            else -> finish(AppResult.Failure(deniedReason())) // denied or restricted
        }
    }

    /** Called when the user answers the permission prompt (and once when the delegate is set). */
    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        if (!finished) handleAuthorization()
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        // CoreLocation often starts with the last known (cached) position, which may be from
        // somewhere else; wait for a fresh fix. The timeout still applies.
        if (-location.timestamp.timeIntervalSinceNow > MAX_FIX_AGE_SECONDS) return
        // A negative accuracy means CoreLocation marks the coordinate itself as invalid
        if (location.horizontalAccuracy < 0) return
        val point = location.coordinate.useContents { GeoPoint(latitude, longitude) }
        finish(
            AppResult.Success(
                LocationFix(
                    point = point,
                    accuracyMeters = location.horizontalAccuracy,
                    isSimulated = location.sourceInformation?.isSimulatedBySoftware == true,
                )
            )
        )
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
        val denied = manager.authorizationStatus != kCLAuthorizationStatusAuthorizedWhenInUse &&
            manager.authorizationStatus != kCLAuthorizationStatusAuthorizedAlways
        finish(AppResult.Failure(if (denied) deniedReason() else LocationError.Unavailable))
    }

    /** With Location turned off system-wide the app also looks "denied"; tell the two apart. */
    private fun deniedReason(): LocationError =
        if (CLLocationManager.locationServicesEnabled()) LocationError.PermissionDenied else LocationError.ServicesDisabled

    private fun finish(result: AppResult<LocationFix, LocationError>) {
        if (finished) return
        finished = true
        stop()
        onResult(result)
    }

    private fun stop() {
        timeout?.invalidate()
        timeout = null
        manager.stopUpdatingLocation()
        manager.delegate = null
    }
}
