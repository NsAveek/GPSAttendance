package aveek.isotopsoftware.gpsattendance.profile.domain

import kotlinx.coroutines.flow.StateFlow

/** How the clock on Home is drawn. */
enum class ClockStyle { DIGITAL, ANALOG }

interface ClockStyleRepository {
    val clockStyle: StateFlow<ClockStyle>
    fun setClockStyle(style: ClockStyle)
}

class ObserveClockStyleUseCase(private val repository: ClockStyleRepository) {
    operator fun invoke(): StateFlow<ClockStyle> = repository.clockStyle
}

class SetClockStyleUseCase(private val repository: ClockStyleRepository) {
    operator fun invoke(style: ClockStyle) = repository.setClockStyle(style)
}
