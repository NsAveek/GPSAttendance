package aveek.isotopsoftware.gpsattendance.profile.domain

import kotlinx.coroutines.flow.StateFlow

/** How Home is laid out, chosen in Profile › Settings. */
enum class HomeLayout {
    /** A big status card with the clock and the main button, then today's time and recent days. */
    STATUS_HERO,

    /** The office day as a ring, today's totals, and the main button at the bottom. */
    WORKDAY_RING,

    /** Today's timeline up front, with the main button in a bar at the bottom. */
    TIMELINE_FIRST,
}

interface HomeLayoutRepository {
    val homeLayout: StateFlow<HomeLayout>
    fun setHomeLayout(layout: HomeLayout)
}

class ObserveHomeLayoutUseCase(private val repository: HomeLayoutRepository) {
    operator fun invoke(): StateFlow<HomeLayout> = repository.homeLayout
}

class SetHomeLayoutUseCase(private val repository: HomeLayoutRepository) {
    operator fun invoke(layout: HomeLayout) = repository.setHomeLayout(layout)
}
