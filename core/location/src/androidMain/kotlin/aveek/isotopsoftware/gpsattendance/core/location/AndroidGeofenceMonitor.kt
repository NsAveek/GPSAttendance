package aveek.isotopsoftware.gpsattendance.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Watches the office with Google Play services geofencing. Transitions arrive in
 * [GeofenceBroadcastReceiver], also when the app isn't running. Android removes geofences on
 * reboot and when the app's data is cleared; the app registers again when Home opens.
 */
class AndroidGeofenceMonitor(context: Context) : GeofenceMonitor {

    private val appContext = context.applicationContext
    private val client = LocationServices.getGeofencingClient(appContext)

    private val pendingIntent: PendingIntent by lazy {
        // Mutable: Play services adds the transition details to the intent
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        PendingIntent.getBroadcast(appContext, 0, Intent(appContext, GeofenceBroadcastReceiver::class.java), flags)
    }

    override fun hasBackgroundPermission(): Boolean {
        val fine = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        // Before Android 10, foreground location also covered the background
        val background = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        return fine && background
    }

    @SuppressLint("MissingPermission") // checked by hasBackgroundPermission()
    override suspend fun start(region: GeoRegion): GeofenceProblem? {
        if (!hasBackgroundPermission()) return GeofenceProblem.BACKGROUND_PERMISSION_MISSING
        val geofence = Geofence.Builder()
            .setRequestId(region.id)
            .setCircularRegion(region.center.latitude, region.center.longitude, region.radiusMeters.toFloat())
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
            .build()
        val request = GeofencingRequest.Builder()
            // No event for where the phone is right now: check-in already proved the employee is inside
            .setInitialTrigger(0)
            .addGeofence(geofence)
            .build()
        // Only one office is watched: clear any earlier fence first
        client.removeGeofences(pendingIntent).awaitSuccess()
        return if (client.addGeofences(request, pendingIntent).awaitSuccess()) null else GeofenceProblem.UNAVAILABLE
    }

    override suspend fun stop() {
        client.removeGeofences(pendingIntent).awaitSuccess()
    }

    private fun granted(permission: String) =
        appContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}

/** True when the Play services task succeeded. */
private suspend fun Task<*>.awaitSuccess(): Boolean = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task -> if (continuation.isActive) continuation.resume(task.isSuccessful) }
}
