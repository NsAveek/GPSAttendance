package aveek.isotopsoftware.gpsattendance.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * One high-accuracy fix from Google's fused location provider. The runtime permission is
 * requested by the UI (it needs an Activity); this only checks it.
 */
class AndroidLocationProvider(context: Context) : LocationProvider {

    private val appContext = context.applicationContext
    private val client = LocationServices.getFusedLocationProviderClient(appContext)

    override suspend fun currentLocation(): AppResult<LocationFix, LocationError> {
        val fine = isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (!fine) {
            return AppResult.Failure(if (coarse) LocationError.ApproximateOnly else LocationError.PermissionDenied)
        }
        if (!locationServicesEnabled()) return AppResult.Failure(LocationError.ServicesDisabled)

        val location = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) { awaitCurrentLocation() }
            ?: return AppResult.Failure(LocationError.Unavailable)

        return AppResult.Success(
            LocationFix(
                point = GeoPoint(location.latitude, location.longitude),
                accuracyMeters = if (location.hasAccuracy()) location.accuracy.toDouble() else null,
                isSimulated = location.isMockLocation(),
            )
        )
    }

    private fun isGranted(permission: String): Boolean =
        appContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun locationServicesEnabled(): Boolean {
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.isLocationEnabled
        } else {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    // Fine location permission is checked in currentLocation() before this is called
    @SuppressLint("MissingPermission")
    private suspend fun awaitCurrentLocation(): Location? = suspendCancellableCoroutine { continuation ->
        val cancellation = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token)
            .addOnSuccessListener { location -> continuation.resume(location) }
            .addOnFailureListener { continuation.resume(null) }
            .addOnCanceledListener { continuation.resume(null) }
        continuation.invokeOnCancellation { cancellation.cancel() }
    }
}

private fun Location.isMockLocation(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        isMock
    } else {
        @Suppress("DEPRECATION")
        isFromMockProvider
    }
