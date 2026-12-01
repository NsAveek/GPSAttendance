package aveek.isotopsoftware.gpsattendance.attendance.presentation

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOutReason
import aveek.isotopsoftware.gpsattendance.attendance.domain.presenceSegments
import aveek.isotopsoftware.gpsattendance.attendance.domain.totals
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import aveek.isotopsoftware.gpsattendance.core.time.localMinuteToEpochMillis
import kotlinx.datetime.TimeZone
import kotlin.math.ceil

private const val HOUR_MILLIS = 60 * 60 * 1000L
private const val MINUTE_MILLIS = 60 * 1000L
private const val MAX_TICKS = 4

enum class TimelineMarkerKind { CHECK_IN, LEFT, RETURNED, CHECK_OUT, NOW }

/** A stretch of the bar, as fractions (0–1) of its width. */
data class TimelineSegmentUi(val startFraction: Float, val endFraction: Float, val inOffice: Boolean)

/** A point on the bar. Only check-in, check-out and "now" carry a label, to keep the bar readable. */
data class TimelineMarkerUi(val fraction: Float, val kind: TimelineMarkerKind, val label: UiText?)

/** An hour mark under the bar. */
data class TimelineTickUi(val fraction: Float, val label: UiText)

/** One row of the detailed (vertical) timeline. */
data class TimelineEntryUi(
    val id: String,
    val kind: TimelineMarkerKind,
    val time: UiText,
    val title: UiText,
    /** How long the stretch after this entry lasted, e.g. "Away · 1h 5m". */
    val detail: UiText?,
)

/**
 * The working day for both views: the bar across the office hours on Home, and the detailed list
 * when it's opened. Built in shared code so Android and iOS show exactly the same day.
 */
data class DayTimelineUi(
    val segments: List<TimelineSegmentUi>,
    val markers: List<TimelineMarkerUi>,
    val ticks: List<TimelineTickUi>,
    val entries: List<TimelineEntryUi>,
    /** "In office 6h 40m · Away 1h 5m" */
    val totals: UiText,
    /** "6h 40m" and "1h 5m", for layouts that show them separately. */
    val inOfficeTotal: UiText,
    val awayTotal: UiText,
    /** How many times the employee left the office. */
    val lapseCount: Int,
    /** Time in the office as a share (0–1) of the office's working hours, e.g. 6h 40m of 9h. */
    val workdayProgress: Float,
    /** "of a 9h day" */
    val workdayLength: UiText,
    /** The check-in time, e.g. "08:57". */
    val checkedIn: UiText,
    /** The office's closing time, e.g. "18:00". */
    val dayEnds: UiText,
    /** First and last time on the bar or ring, e.g. "08:00" and "18:00". */
    val rangeStart: UiText,
    val rangeEnd: UiText,
    /** Still running (not checked out): the bar ends at "now". */
    val isLive: Boolean,
)

/**
 * Lays [record] out over a range that covers the office's working hours and the whole day as
 * it happened (an early check-in or a late check-out widens it), rounded to whole hours.
 */
fun buildDayTimeline(record: AttendanceRecord, nowMillis: Long, timeZone: TimeZone): DayTimelineUi {
    val segments = record.presenceSegments(nowMillis)
    val dayEnd = (record.checkedOutAtMillis ?: nowMillis).coerceAtLeast(record.checkedInAtMillis)
    val isLive = !record.isCheckedOut

    val date = epochMillisToLocalDateTime(record.checkedInAtMillis, timeZone).date
    val midnight = localMinuteToEpochMillis(date, 0, timeZone)
    val opens = localMinuteToEpochMillis(date, record.office.opensAtMinute, timeZone)
    val closes = localMinuteToEpochMillis(date, record.office.closesAtMinute, timeZone)
    val rangeStart = floorToHour(minOf(opens, record.checkedInAtMillis), midnight)
    val rangeEnd = ceilToHour(maxOf(closes, dayEnd), midnight).coerceAtLeast(rangeStart + HOUR_MILLIS)
    fun fraction(millis: Long): Float =
        ((millis - rangeStart).toDouble() / (rangeEnd - rangeStart)).coerceIn(0.0, 1.0).toFloat()

    val markers = buildList {
        add(TimelineMarkerUi(fraction(record.checkedInAtMillis), TimelineMarkerKind.CHECK_IN, time(record.checkedInAtMillis)))
        segments.drop(1).forEach { segment ->
            val kind = if (segment.inOffice) TimelineMarkerKind.RETURNED else TimelineMarkerKind.LEFT
            add(TimelineMarkerUi(fraction(segment.startMillis), kind, null))
        }
        add(
            if (isLive) {
                TimelineMarkerUi(fraction(dayEnd), TimelineMarkerKind.NOW, UiText(AttendanceText.TIMELINE_NOW))
            } else {
                TimelineMarkerUi(fraction(dayEnd), TimelineMarkerKind.CHECK_OUT, time(dayEnd))
            }
        )
    }

    val hours = ((rangeEnd - rangeStart) / HOUR_MILLIS).toInt()
    val step = ceil(hours / MAX_TICKS.toDouble()).toInt().coerceAtLeast(1)
    val ticks = (0..hours step step).map { hour ->
        val at = rangeStart + hour * HOUR_MILLIS
        TimelineTickUi(fraction(at), time(at))
    }

    val entries = buildList {
        segments.forEachIndexed { index, segment ->
            val kind = when {
                index == 0 -> TimelineMarkerKind.CHECK_IN
                segment.inOffice -> TimelineMarkerKind.RETURNED
                else -> TimelineMarkerKind.LEFT
            }
            val title = when (kind) {
                TimelineMarkerKind.CHECK_IN -> AttendanceText.TIMELINE_CHECKED_IN
                TimelineMarkerKind.RETURNED -> AttendanceText.TIMELINE_RETURNED
                else -> AttendanceText.TIMELINE_LEFT
            }
            val running = isLive && index == segments.lastIndex
            val detail = when {
                segment.inOffice && running -> AttendanceText.TIMELINE_IN_OFFICE_SO_FAR
                segment.inOffice -> AttendanceText.TIMELINE_IN_OFFICE_FOR
                running -> AttendanceText.TIMELINE_AWAY_SO_FAR
                else -> AttendanceText.TIMELINE_AWAY_FOR
            }
            add(
                TimelineEntryUi(
                    id = "${kind.name}-${segment.startMillis}",
                    kind = kind,
                    time = time(segment.startMillis),
                    title = UiText(title),
                    detail = UiText(detail, TextArg.Text(durationText(segment.durationMillis))),
                )
            )
        }
        if (segments.isEmpty()) {
            add(
                TimelineEntryUi(
                    id = "CHECK_IN-${record.checkedInAtMillis}",
                    kind = TimelineMarkerKind.CHECK_IN,
                    time = time(record.checkedInAtMillis),
                    title = UiText(AttendanceText.TIMELINE_CHECKED_IN),
                    detail = null,
                )
            )
        }
        val endTitle = when (record.autoCheckOut?.reason) {
            AutoCheckOutReason.LEFT_AND_DID_NOT_RETURN -> AttendanceText.TIMELINE_AUTO_CHECKED_OUT_LEFT
            AutoCheckOutReason.END_OF_DAY -> AttendanceText.TIMELINE_AUTO_CHECKED_OUT_END_OF_DAY
            null -> if (isLive) AttendanceText.TIMELINE_NOW else AttendanceText.TIMELINE_CHECKED_OUT
        }
        add(
            TimelineEntryUi(
                id = "END-$dayEnd",
                kind = if (isLive) TimelineMarkerKind.NOW else TimelineMarkerKind.CHECK_OUT,
                time = time(dayEnd),
                title = UiText(endTitle),
                detail = null,
            )
        )
    }

    val totals = segments.totals()
    val workdayMillis = (closes - opens).coerceAtLeast(MINUTE_MILLIS)
    return DayTimelineUi(
        segments = segments.map { TimelineSegmentUi(fraction(it.startMillis), fraction(it.endMillis), it.inOffice) },
        markers = markers,
        ticks = ticks,
        entries = entries,
        totals = UiText(
            AttendanceText.TIMELINE_TOTALS,
            TextArg.Text(durationText(totals.inOfficeMillis)),
            TextArg.Text(durationText(totals.awayMillis)),
        ),
        isLive = isLive,
        inOfficeTotal = durationText(totals.inOfficeMillis),
        awayTotal = durationText(totals.awayMillis),
        lapseCount = segments.count { !it.inOffice },
        workdayProgress = (totals.inOfficeMillis.toDouble() / workdayMillis).coerceIn(0.0, 1.0).toFloat(),
        workdayLength = UiText(AttendanceText.TIMELINE_WORKDAY_LENGTH, TextArg.Text(durationText(workdayMillis))),
        checkedIn = time(record.checkedInAtMillis),
        dayEnds = time(closes),
        rangeStart = time(rangeStart),
        rangeEnd = time(rangeEnd),
    )
}

private fun time(millis: Long) = UiText(AttendanceText.TIMELINE_TIME, TextArg.Time(millis))

/** A duration as text: "6h 40m", or "35m" under an hour. */
internal fun durationText(millis: Long): UiText {
    val minutes = (millis / MINUTE_MILLIS).toInt()
    return if (minutes >= 60) {
        UiText(AttendanceText.DURATION_HOURS_MINUTES, TextArg.Number(minutes / 60), TextArg.Number(minutes % 60))
    } else {
        UiText(AttendanceText.DURATION_MINUTES, TextArg.Number(minutes))
    }
}

private fun floorToHour(millis: Long, midnight: Long): Long = midnight + ((millis - midnight) / HOUR_MILLIS) * HOUR_MILLIS

private fun ceilToHour(millis: Long, midnight: Long): Long {
    val floored = floorToHour(millis, midnight)
    return if (floored == millis) millis else floored + HOUR_MILLIS
}
