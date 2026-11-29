package aveek.isotopsoftware.gpsattendance.core.time

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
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

/** Milliseconds from [nowMillis] until the next local midnight in [timeZone] (at least 1 s). */
@OptIn(ExperimentalTime::class)
fun millisUntilNextLocalMidnight(nowMillis: Long, timeZone: TimeZone): Long {
    val today = epochMillisToLocalDateTime(nowMillis, timeZone).date
    val nextMidnight = today.plus(1, DateTimeUnit.DAY).atStartOfDayIn(timeZone)
    return (nextMidnight.toEpochMilliseconds() - nowMillis).coerceAtLeast(1_000)
}
