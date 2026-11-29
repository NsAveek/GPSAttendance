package aveek.isotopsoftware.gpsattendance.profile

import aveek.isotopsoftware.gpsattendance.core.storage.InMemoryKeyValueStore
import aveek.isotopsoftware.gpsattendance.profile.data.KeyValueClockStyleRepository
import aveek.isotopsoftware.gpsattendance.profile.data.KeyValueThemeRepository
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyle
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileText
import aveek.isotopsoftware.gpsattendance.profile.presentation.clockOptionsFor
import aveek.isotopsoftware.gpsattendance.profile.presentation.themeOptionsFor
import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileTest {

    @Test
    fun themeChoiceIsSavedAndRestored() {
        val store = InMemoryKeyValueStore()
        KeyValueThemeRepository(store).setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, KeyValueThemeRepository(store).themeMode.value)
    }

    @Test
    fun defaultsToSystemTheme() {
        assertEquals(ThemeMode.SYSTEM, KeyValueThemeRepository(InMemoryKeyValueStore()).themeMode.value)
    }

    @Test
    fun exactlyOneThemeOptionIsSelected() {
        val options = themeOptionsFor(ThemeMode.LIGHT)
        assertEquals(listOf(ThemeMode.LIGHT), options.filter { it.selected }.map { it.mode })
    }

    @Test
    fun clockStyleDefaultsToDigitalAndIsSaved() {
        val store = InMemoryKeyValueStore()
        assertEquals(ClockStyle.DIGITAL, KeyValueClockStyleRepository(store).clockStyle.value)

        KeyValueClockStyleRepository(store).setClockStyle(ClockStyle.ANALOG)

        assertEquals(ClockStyle.ANALOG, KeyValueClockStyleRepository(store).clockStyle.value)
    }

    @Test
    fun clockOptionsMarkTheChosenStyle() {
        val options = clockOptionsFor(ClockStyle.ANALOG)
        assertEquals(listOf(ProfileText.CLOCK_DIGITAL, ProfileText.CLOCK_ANALOG), options.map { it.label.key })
        assertEquals(listOf(ClockStyle.ANALOG), options.filter { it.selected }.map { it.style })
    }
}
