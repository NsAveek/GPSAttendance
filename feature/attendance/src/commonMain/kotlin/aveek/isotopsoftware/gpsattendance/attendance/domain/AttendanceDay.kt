package aveek.isotopsoftware.gpsattendance.attendance.domain

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/**
 * The record checked in on [date], if any. A working day ends at local midnight: after that,
 * yesterday's record (checked out or not) no longer counts and the day starts again.
 */
fun List<AttendanceRecord>.recordOn(date: LocalDate, timeZone: TimeZone): AttendanceRecord? =
    firstOrNull { epochMillisToLocalDateTime(it.checkedInAtMillis, timeZone).date == date }
