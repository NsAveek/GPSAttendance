package aveek.isotopsoftware.gpsattendance.profile.domain

import kotlinx.coroutines.flow.StateFlow

/** The app's colour theme. SYSTEM follows the device's light or dark setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

interface ThemeRepository {
    val themeMode: StateFlow<ThemeMode>
    fun setThemeMode(mode: ThemeMode)
}
