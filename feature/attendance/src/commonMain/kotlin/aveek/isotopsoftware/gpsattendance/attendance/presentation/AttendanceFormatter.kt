package aveek.isotopsoftware.gpsattendance.attendance.presentation

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

/** A day's check-in (and check-out), formatted the same way on Android and iOS. */
data class AttendanceRecordUi(
    val id: String,
    val dateLabel: String,
    val timeLabel: String,
    val officeName: String,
    val distanceLabel: String,
)

internal object AttendanceFormatter {
    private val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    fun toUi(record: AttendanceRecord, timeZone: TimeZone): AttendanceRecordUi = AttendanceRecordUi(
        id = record.id,
        dateLabel = dateLabel(record.checkedInAtMillis, timeZone),
        timeLabel = record.checkOut?.let {
            "In ${timeLabel(record.checkedInAtMillis, timeZone)} · Out ${timeLabel(it.atMillis, timeZone)}"
        } ?: "In ${timeLabel(record.checkedInAtMillis, timeZone)}",
        officeName = record.office.name,
        distanceLabel = "${record.checkIn.distanceMeters.roundToInt()} m from office",
    )

    /** e.g. "Sun, 29 Nov 2026" */
    fun dateLabel(millis: Long, timeZone: TimeZone): String {
        val dateTime = epochMillisToLocalDateTime(millis, timeZone)
        val dayName = dateTime.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
        return "$dayName, ${formatDate(dateTime.date)}"
    }

    /** e.g. "09:05" (24-hour) */
    fun timeLabel(millis: Long, timeZone: TimeZone): String {
        val dateTime = epochMillisToLocalDateTime(millis, timeZone)
        return "${dateTime.hour.toString().padStart(2, '0')}:${dateTime.minute.toString().padStart(2, '0')}"
    }

    // Read the parts from the ISO form (yyyy-MM-dd), which is stable across kotlinx-datetime versions
    private fun formatDate(date: LocalDate): String {
        val iso = date.toString()
        val year = iso.substring(0, 4)
        val month = iso.substring(5, 7).toInt()
        val day = iso.substring(8, 10).toInt()
        return "$day ${monthNames[month - 1]} $year"
    }
}
