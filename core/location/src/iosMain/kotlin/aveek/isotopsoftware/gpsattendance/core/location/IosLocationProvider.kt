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
import platform.CoreLocation.kCLErrorDomain
import platform.CoreLocation.kCLErrorLocationUnknown
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSRunLoop
import platform.Foundation.NSRunLoopCommonModes
import platform.Foundation.NSTimer
import platform.Foundation.timeIntervalSinceNow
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

/**
 * A fix at least this accurate ends the request at once. Rougher fresh fixes (Wi-Fi or cell
 * estimates before GPS settles) are kept. The best one is reported once [BEST_FIX_GRACE_SECONDS]
 * have passed if it is within [SETTLE_EARLY_MAX_ACCURACY_METERS], otherwise at the timeout.
 */
private const val GOOD_ENOUGH_ACCURACY_METERS = 50.0

/** How long to wait for a better fix before settling for the best one so far (often ~65 m indoors). */
private const val BEST_FIX_GRACE_SECONDS = 3.0

/**
 * Settling early needs a fix at least this good (the usual office radius). A rougher one, such
 * as a cell estimate, would read as "precise location off", so keep waiting until the timeout.
 */
private const val SETTLE_EARLY_MAX_ACCURACY_METERS = 100.0

@OptIn(ExperimentalForeignApi::class)
private class SingleLocationRequest(
    private val onResult: (AppResult<LocationFix, LocationError>) -> Unit,
) : NSObject(), CLLocationManagerDelegateProtocol {

    private val manager = CLLocationManager()
    private var finished = false
    private var locationRequested = false
    private var timeout: NSTimer? = null
    private var bestFix: CLLocation? = null
    private var requestedAt: NSDate? = null
    private var graceTimer: NSTimer? = null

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
                    // position. A fresh, accurate fix ends it early; updates stop in finish()
                    requestedAt = NSDate()
                    manager.startUpdatingLocation()
                    val timer = NSTimer.timerWithTimeInterval(
                        LOCATION_TIMEOUT_MILLIS / 1000.0,
                        repeats = false,
                    ) { _ ->
                        // Out of time: the best fresh fix so far, however rough, or none
                        val best = bestFix
                        finish(if (best != null) AppResult.Success(best.toFix()) else AppResult.Failure(LocationError.Unavailable))
                    }
                    // Common modes, so the timeout still fires while the user is scrolling
                    NSRunLoop.mainRunLoop.addTimer(timer, forMode = NSRunLoopCommonModes)
                    timeout = timer
                    // A still phone may send few updates; check again once the grace time is over
                    val grace = NSTimer.timerWithTimeInterval(BEST_FIX_GRACE_SECONDS, repeats = false) { _ ->
                        settleEarlyIfGoodEnough()
                    }
                    NSRunLoop.mainRunLoop.addTimer(grace, forMode = NSRunLoopCommonModes)
                    graceTimer = grace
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
        if (location.horizontalAccuracy <= GOOD_ENOUGH_ACCURACY_METERS) {
            finish(AppResult.Success(location.toFix()))
            return
        }
        val best = bestFix
        if (best == null || location.horizontalAccuracy < best.horizontalAccuracy) bestFix = location
        val waited = requestedAt?.let { -it.timeIntervalSinceNow } ?: 0.0
        if (waited >= BEST_FIX_GRACE_SECONDS) settleEarlyIfGoodEnough()
    }

    /** Indoors the accuracy may never get under 50 m; don't hold every check for the full timeout. */
    private fun settleEarlyIfGoodEnough() {
        val best = bestFix ?: return
        if (best.horizontalAccuracy <= SETTLE_EARLY_MAX_ACCURACY_METERS) finish(AppResult.Success(best.toFix()))
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
        // "Location unknown" is temporary while updating: CoreLocation keeps trying
        if (didFailWithError.domain == kCLErrorDomain && didFailWithError.code == kCLErrorLocationUnknown) return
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

    private fun CLLocation.toFix(): LocationFix = LocationFix(
        point = coordinate.useContents { GeoPoint(latitude, longitude) },
        accuracyMeters = horizontalAccuracy,
        isSimulated = sourceInformation?.isSimulatedBySoftware == true,
    )

    private fun stop() {
        timeout?.invalidate()
        timeout = null
        graceTimer?.invalidate()
        graceTimer = null
        bestFix = null
        requestedAt = null
        manager.stopUpdatingLocation()
        manager.delegate = null
    }
}
