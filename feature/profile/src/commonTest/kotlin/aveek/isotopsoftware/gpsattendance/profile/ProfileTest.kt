package aveek.isotopsoftware.gpsattendance.profile

import aveek.isotopsoftware.gpsattendance.core.storage.InMemoryKeyValueStore
import aveek.isotopsoftware.gpsattendance.profile.data.KeyValueHomeLayoutRepository
import aveek.isotopsoftware.gpsattendance.profile.data.KeyValueThemeRepository
import aveek.isotopsoftware.gpsattendance.profile.domain.HomeLayout
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileText
import aveek.isotopsoftware.gpsattendance.profile.presentation.layoutOptionsFor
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
    fun homeLayoutDefaultsToTheStatusCardAndIsSaved() {
        val store = InMemoryKeyValueStore()
        assertEquals(HomeLayout.STATUS_HERO, KeyValueHomeLayoutRepository(store).homeLayout.value)

        KeyValueHomeLayoutRepository(store).setHomeLayout(HomeLayout.WORKDAY_RING)

        assertEquals(HomeLayout.WORKDAY_RING, KeyValueHomeLayoutRepository(store).homeLayout.value)
    }

    @Test
    fun layoutOptionsMarkTheChosenLayout() {
        val options = layoutOptionsFor(HomeLayout.WORKDAY_RING)
        assertEquals(
            listOf(ProfileText.LAYOUT_STATUS_HERO, ProfileText.LAYOUT_WORKDAY_RING, ProfileText.LAYOUT_TIMELINE_FIRST),
            options.map { it.label.key },
        )
        assertEquals(listOf(HomeLayout.WORKDAY_RING), options.filter { it.selected }.map { it.layout })
    }
}
