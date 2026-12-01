package aveek.isotopsoftware.gpsattendance.profile.data

import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import aveek.isotopsoftware.gpsattendance.profile.domain.HomeLayout
import aveek.isotopsoftware.gpsattendance.profile.domain.HomeLayoutRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val HOME_LAYOUT_KEY = "home_layout"

/** Saves the Home layout, so it survives app restarts. The status card by default. */
class KeyValueHomeLayoutRepository(private val store: KeyValueStore) : HomeLayoutRepository {
    private val layout = MutableStateFlow(
        HomeLayout.entries.firstOrNull { it.name == store.getString(HOME_LAYOUT_KEY) } ?: HomeLayout.STATUS_HERO
    )
    override val homeLayout: StateFlow<HomeLayout> = layout.asStateFlow()

    override fun setHomeLayout(layout: HomeLayout) {
        store.putString(HOME_LAYOUT_KEY, layout.name)
        this.layout.value = layout
    }
}
