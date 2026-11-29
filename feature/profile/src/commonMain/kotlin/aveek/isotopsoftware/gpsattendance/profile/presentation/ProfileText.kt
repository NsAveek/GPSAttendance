package aveek.isotopsoftware.gpsattendance.profile.presentation

import aveek.isotopsoftware.gpsattendance.core.text.TextKey

/** Every user-facing string of the profile feature. The words are in strings.xml / Localizable.strings. */
enum class ProfileText(override val resourceKey: String) : TextKey {
    THEME_SYSTEM("profile_theme_system"),
    THEME_LIGHT("profile_theme_light"),
    THEME_DARK("profile_theme_dark"),
    CLOCK_DIGITAL("profile_clock_digital"),
    CLOCK_ANALOG("profile_clock_analog"),
}
