package aveek.isotopsoftware.gpsattendance.attendance.domain

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceChange

/** A stretch of the working day spent inside the office radius, or away from it. */
data class PresenceSegment(val startMillis: Long, val endMillis: Long, val inOffice: Boolean) {
    val durationMillis: Long get() = endMillis - startMillis
}

/**
 * The day from check-in to check-out (or to [nowMillis] while the day is still open), split
 * into time in the office and time away. The employee is in the office at check-in; each
 * [PresenceChange] switches between the two. Repeated changes in the same direction are ignored.
 */
fun AttendanceRecord.presenceSegments(nowMillis: Long): List<PresenceSegment> {
    val start = checkedInAtMillis
    val end = (checkedOutAtMillis ?: nowMillis).coerceAtLeast(start)
    val segments = mutableListOf<PresenceSegment>()
    var segmentStart = start
    var inOffice = true
    for (event in presence.sortedBy { it.atMillis }) {
        if (event.atMillis <= start || event.atMillis > end) continue
        val nowInOffice = event.change == PresenceChange.RETURNED
        if (nowInOffice == inOffice) continue
        segments += PresenceSegment(segmentStart, event.atMillis, inOffice)
        segmentStart = event.atMillis
        inOffice = nowInOffice
    }
    segments += PresenceSegment(segmentStart, end, inOffice)
    return segments.filter { it.durationMillis > 0 }
}

/** Total time in the office and away, in milliseconds. */
data class PresenceTotals(val inOfficeMillis: Long, val awayMillis: Long)

fun List<PresenceSegment>.totals(): PresenceTotals = PresenceTotals(
    inOfficeMillis = filter { it.inOffice }.sumOf { it.durationMillis },
    awayMillis = filterNot { it.inOffice }.sumOf { it.durationMillis },
)
