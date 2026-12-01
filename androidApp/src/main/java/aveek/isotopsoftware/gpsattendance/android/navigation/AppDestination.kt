package aveek.isotopsoftware.gpsattendance.android.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation destinations (Navigation Compose serializable routes). */
sealed interface AppDestination {
    // Signed-out graph
    @Serializable data object Login : AppDestination
    @Serializable data object Registration : AppDestination

    // Signed-in graph
    @Serializable data object Home : AppDestination
    @Serializable data object Profile : AppDestination
    @Serializable data object History : AppDestination
    @Serializable data object OfficePicker : AppDestination
    @Serializable data object DayTimeline : AppDestination
}
