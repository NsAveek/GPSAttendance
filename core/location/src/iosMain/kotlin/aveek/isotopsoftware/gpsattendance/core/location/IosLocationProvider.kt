package aveek.isotopsoftware.gpsattendance.core.location

import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSError
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * One fix from CoreLocation. Asks for "While Using the App" permission the first time
 * (iOS shows its own prompt, with the text from Info.plist).
 */
class IosLocationProvider : LocationProvider {

    // CLLocationManager holds its delegate weakly, so keep the running request alive here
    private var activeRequest: SingleLocationRequest? = null

    override suspend fun currentLocation(): AppResult<GeoPoint, LocationError> =
        withContext(Dispatchers.Main) {
            withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) { requestOnce() }
                ?: AppResult.Failure(LocationError.Unavailable)
        }

    private suspend fun requestOnce(): AppResult<GeoPoint, LocationError> =
        suspendCancellableCoroutine { continuation ->
            val request = SingleLocationRequest { result ->
                activeRequest = null
                if (continuation.isActive) continuation.resume(result)
            }
            activeRequest = request
            // Cancellation (timeout) happens on the main dispatcher, the same thread as the request
            continuation.invokeOnCancellation {
                request.cancel()
                activeRequest = null
            }
            request.start()
        }
}

@OptIn(ExperimentalForeignApi::class)
private class SingleLocationRequest(
    private val onResult: (AppResult<GeoPoint, LocationError>) -> Unit,
) : NSObject(), CLLocationManagerDelegateProtocol {

    private val manager = CLLocationManager()
    private var finished = false
    private var locationRequested = false

    fun start() {
        manager.delegate = this
        manager.desiredAccuracy = kCLLocationAccuracyBest
        handleAuthorization()
    }

    fun cancel() {
        finished = true
        manager.delegate = null
    }

    private fun handleAuthorization() {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> {
                if (!locationRequested) {
                    locationRequested = true
                    manager.requestLocation()
                }
            }
            else -> finish(AppResult.Failure(LocationError.PermissionDenied)) // denied or restricted
        }
    }

    /** Called when the user answers the permission prompt (and once when the delegate is set). */
    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        if (!finished) handleAuthorization()
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val location = didUpdateLocations.lastOrNull() as? CLLocation
            ?: return finish(AppResult.Failure(LocationError.Unavailable))
        val simulated = location.sourceInformation?.isSimulatedBySoftware == true
        val result = when {
            simulated -> AppResult.Failure(LocationError.MockLocation)
            location.horizontalAccuracy < 0 || location.horizontalAccuracy > MAX_ACCEPTED_ACCURACY_METERS ->
                AppResult.Failure(LocationError.PreciseLocationRequired)
            else -> location.coordinate.useContents { AppResult.Success(GeoPoint(latitude, longitude)) }
        }
        finish(result)
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
        val denied = manager.authorizationStatus != kCLAuthorizationStatusAuthorizedWhenInUse &&
            manager.authorizationStatus != kCLAuthorizationStatusAuthorizedAlways
        finish(AppResult.Failure(if (denied) LocationError.PermissionDenied else LocationError.Unavailable))
    }

    private fun finish(result: AppResult<GeoPoint, LocationError>) {
        if (finished) return
        finished = true
        manager.delegate = null
        onResult(result)
    }
}
