package aveek.isotopsoftware.gpsattendance.attendance.presentation

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import kotlin.math.roundToInt

/**
 * A day's check-in (and check-out), ready to display on Android and iOS. Dates and times are
 * formatted by each platform for the device's language and 12/24-hour setting.
 */
data class AttendanceRecordUi(
    val id: String,
    val dateLabel: UiText,
    val timeLabel: UiText,
    val officeName: String,
    val distanceLabel: UiText,
)

internal object AttendanceFormatter {
    private fun timeLabel(record: AttendanceRecord): UiText {
        val checkIn = TextArg.Time(record.checkedInAtMillis)
        val checkedOutAt = record.checkedOutAtMillis ?: return UiText(AttendanceText.RECORD_TIME_IN, checkIn)
        val key = if (record.autoCheckOut != null) AttendanceText.RECORD_TIME_IN_AUTO_OUT else AttendanceText.RECORD_TIME_IN_OUT
        return UiText(key, checkIn, TextArg.Time(checkedOutAt))
    }

    fun toUi(record: AttendanceRecord): AttendanceRecordUi = AttendanceRecordUi(
        id = record.id,
        dateLabel = UiText(AttendanceText.RECORD_DATE, TextArg.Date(record.checkedInAtMillis)),
        timeLabel = timeLabel(record),
        officeName = record.office.name,
        distanceLabel = UiText(AttendanceText.RECORD_DISTANCE, TextArg.Number(record.checkIn.distanceMeters.roundToInt())),
    )
}
