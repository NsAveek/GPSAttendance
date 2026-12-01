package aveek.isotopsoftware.gpsattendance.profile.presentation

import aveek.isotopsoftware.gpsattendance.core.text.TextKey

/** Every user-facing string of the profile feature. The words are in strings.xml / Localizable.strings. */
enum class ProfileText(override val resourceKey: String) : TextKey {
    THEME_SYSTEM("profile_theme_system"),
    THEME_LIGHT("profile_theme_light"),
    THEME_DARK("profile_theme_dark"),
    LAYOUT_STATUS_HERO("profile_layout_status_hero"),
    LAYOUT_STATUS_HERO_DESCRIPTION("profile_layout_status_hero_description"),
    LAYOUT_WORKDAY_RING("profile_layout_workday_ring"),
    LAYOUT_WORKDAY_RING_DESCRIPTION("profile_layout_workday_ring_description"),
    LAYOUT_TIMELINE_FIRST("profile_layout_timeline_first"),
    LAYOUT_TIMELINE_FIRST_DESCRIPTION("profile_layout_timeline_first_description"),
}
