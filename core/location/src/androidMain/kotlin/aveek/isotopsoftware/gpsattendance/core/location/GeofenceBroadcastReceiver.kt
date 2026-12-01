package aveek.isotopsoftware.gpsattendance.core.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Receives geofence transitions from Play services, also when Android starts the app just for
 * one (the Application has already started Koin), and hands them to [GeofenceTransitionHandler].
 */
class GeofenceBroadcastReceiver : BroadcastReceiver(), KoinComponent {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        val transition = when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> RegionTransition.ENTERED
            Geofence.GEOFENCE_TRANSITION_EXIT -> RegionTransition.EXITED
            else -> return
        }
        val atMillis = event.triggeringLocation?.time ?: System.currentTimeMillis()
        val regionIds = event.triggeringGeofences.orEmpty().map { it.requestId }
        val handler = get<GeofenceTransitionHandler>()

        // Keep the receiver alive while the transition is recorded
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                regionIds.forEach { regionId ->
                    try {
                        handler.onTransition(regionId, transition, atMillis)
                    } catch (e: Exception) {
                        // A failed save must not crash the app in the background; the next
                        // transition, or the end-of-day rule, still closes the day correctly
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
