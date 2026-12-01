package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceEvent
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOut
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOutReason
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceChange
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceEvent
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.attendance.presentation.TimelineMarkerKind
import aveek.isotopsoftware.gpsattendance.attendance.presentation.TimelineSegmentUi
import aveek.isotopsoftware.gpsattendance.attendance.presentation.buildDayTimeline
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The day bar and the detailed list for a day with a lunch break. */
class DayTimelineTest {

    private val utc = TimeZone.UTC
    private val hour = 60 * 60 * 1000L
    private val nineAm = 1_764_406_800_000L // 2025-11-29 09:00 UTC
    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), 100.0, opensAtMinute = 9 * 60, closesAtMinute = 18 * 60)

    private val lunchDay = AttendanceRecord(
        id = "r",
        userId = "7",
        office = office,
        checkIn = AttendanceEvent(nineAm, office.location, 5.0, 0.0),
        presence = listOf(
            PresenceEvent(nineAm + 3 * hour, PresenceChange.LEFT_OFFICE), // 12:00
            PresenceEvent(nineAm + 4 * hour, PresenceChange.RETURNED), // 13:00
        ),
    )

    private fun hm(hours: Int, minutes: Int) =
        UiText(AttendanceText.DURATION_HOURS_MINUTES, TextArg.Number(hours), TextArg.Number(minutes))

    @Test
    fun barSpansTheOfficeHoursAndShowsTheLunchBreak() {
        val timeline = buildDayTimeline(lunchDay, nowMillis = nineAm + 6 * hour, timeZone = utc) // 15:00

        // 09:00–18:00 is the range: 9 hours
        assertEquals(
            listOf(
                TimelineSegmentUi(0f, 3f / 9, true),
                TimelineSegmentUi(3f / 9, 4f / 9, false),
                TimelineSegmentUi(4f / 9, 6f / 9, true),
            ),
            timeline.segments,
        )
        assertEquals(
            listOf(TimelineMarkerKind.CHECK_IN, TimelineMarkerKind.LEFT, TimelineMarkerKind.RETURNED, TimelineMarkerKind.NOW),
            timeline.markers.map { it.kind },
        )
        assertEquals(UiText(AttendanceText.TIMELINE_NOW), timeline.markers.last().label)
        assertEquals(listOf(0f, 1f / 3, 2f / 3, 1f), timeline.ticks.map { it.fraction })
        assertTrue(timeline.isLive)
        assertEquals(
            UiText(AttendanceText.TIMELINE_TOTALS, TextArg.Text(hm(5, 0)), TextArg.Text(hm(1, 0))),
            timeline.totals,
        )
        assertEquals(hm(5, 0), timeline.inOfficeTotal)
        assertEquals(hm(1, 0), timeline.awayTotal)
        assertEquals(1, timeline.lapseCount)
        assertEquals(5f / 9, timeline.workdayProgress)
        assertEquals(UiText(AttendanceText.TIMELINE_TIME, TextArg.Time(nineAm + 9 * hour)), timeline.dayEnds)
        assertEquals(UiText(AttendanceText.TIMELINE_TIME, TextArg.Time(nineAm)), timeline.rangeStart)
        assertEquals(UiText(AttendanceText.TIMELINE_TIME, TextArg.Time(nineAm)), timeline.checkedIn)
    }

    @Test
    fun detailedListGivesEachStretch() {
        val entries = buildDayTimeline(lunchDay, nowMillis = nineAm + 6 * hour, timeZone = utc).entries

        assertEquals(
            listOf(TimelineMarkerKind.CHECK_IN, TimelineMarkerKind.LEFT, TimelineMarkerKind.RETURNED, TimelineMarkerKind.NOW),
            entries.map { it.kind },
        )
        assertEquals(UiText(AttendanceText.TIMELINE_IN_OFFICE_FOR, TextArg.Text(hm(3, 0))), entries[0].detail)
        assertEquals(UiText(AttendanceText.TIMELINE_AWAY_FOR, TextArg.Text(hm(1, 0))), entries[1].detail)
        // The stretch still running says "so far"
        assertEquals(UiText(AttendanceText.TIMELINE_IN_OFFICE_SO_FAR, TextArg.Text(hm(2, 0))), entries[2].detail)
        assertEquals(UiText(AttendanceText.TIMELINE_TIME, TextArg.Time(nineAm + 4 * hour)), entries[2].time)
    }

    @Test
    fun lateCheckOutWidensTheRange() {
        val lateDay = lunchDay.copy(checkOut = AttendanceEvent(nineAm + 11 * hour + 30 * 60 * 1000L, office.location, 5.0, 0.0)) // 20:30

        val timeline = buildDayTimeline(lateDay, nowMillis = nineAm + 13 * hour, timeZone = utc)

        // 09:00–21:00: 12 hours, ticks every 3 hours
        assertFalse(timeline.isLive)
        assertEquals(TimelineMarkerKind.CHECK_OUT, timeline.markers.last().kind)
        assertEquals(5, timeline.ticks.size)
        assertEquals(UiText(AttendanceText.TIMELINE_CHECKED_OUT), timeline.entries.last().title)
    }

    @Test
    fun automaticCheckOutSaysWhy() {
        val leftAndGone = lunchDay.copy(
            presence = lunchDay.presence + PresenceEvent(nineAm + 8 * hour, PresenceChange.LEFT_OFFICE),
            autoCheckOut = AutoCheckOut(nineAm + 8 * hour, AutoCheckOutReason.LEFT_AND_DID_NOT_RETURN),
        )

        val timeline = buildDayTimeline(leftAndGone, nowMillis = nineAm + 30 * hour, timeZone = utc)

        assertEquals(UiText(AttendanceText.TIMELINE_AUTO_CHECKED_OUT_LEFT), timeline.entries.last().title)
        // The day ends when they left: no time away after it
        assertEquals(TimelineMarkerKind.RETURNED, timeline.entries[timeline.entries.lastIndex - 1].kind)
    }
}
