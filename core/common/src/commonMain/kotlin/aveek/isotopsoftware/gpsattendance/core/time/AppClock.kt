package aveek.isotopsoftware.gpsattendance.core.time

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Current time as epoch milliseconds. Injected so tests can control "now". */
fun interface AppClock {
    fun nowMillis(): Long
}

object SystemAppClock : AppClock {
    @OptIn(ExperimentalTime::class)
    override fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
}

/** Converts epoch milliseconds to the local date and time in [timeZone]. */
@OptIn(ExperimentalTime::class)
fun epochMillisToLocalDateTime(millis: Long, timeZone: TimeZone): LocalDateTime =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(timeZone)
