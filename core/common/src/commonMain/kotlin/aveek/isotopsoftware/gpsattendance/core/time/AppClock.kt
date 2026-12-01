package aveek.isotopsoftware.gpsattendance.core.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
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

/** Epoch milliseconds of [minuteOfDay] (minutes after midnight) on [date] in [timeZone]. */
@OptIn(ExperimentalTime::class)
fun localMinuteToEpochMillis(date: LocalDate, minuteOfDay: Int, timeZone: TimeZone): Long =
    (date.atStartOfDayIn(timeZone).toEpochMilliseconds() + minuteOfDay * 60_000L)

/** The last millisecond of [date] in [timeZone] (23:59:59.999). */
@OptIn(ExperimentalTime::class)
fun endOfLocalDayMillis(date: LocalDate, timeZone: TimeZone): Long =
    date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(timeZone).toEpochMilliseconds() - 1

/** Emits the current time now and then at the start of every minute. */
fun AppClock.minuteTicks(): Flow<Long> = flow {
    while (true) {
        val now = nowMillis()
        emit(now)
        // Timers can run late while the device sleeps; the next emission re-reads the clock
        delay(60_000L - now % 60_000L)
    }
}
