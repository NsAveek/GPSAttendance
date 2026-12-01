package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

/** The time now, split for display: "16:42" (or "4:42"), ":08", and "PM" on a 12-hour device. */
data class ClockText(val time: String, val seconds: String, val amPm: String, val date: String, val hour: Int)

/** Ticks every second, following the device's 12/24-hour setting and language. */
@Composable
fun rememberClockText(): ClockText {
    val context = LocalContext.current
    val now by produceState(initialValue = Calendar.getInstance()) {
        while (true) {
            val calendar = Calendar.getInstance()
            value = calendar
            delay(1_000L - calendar.get(Calendar.MILLISECOND))
        }
    }
    val is24Hour = DateFormat.is24HourFormat(context)
    return ClockText(
        time = DateFormat.format(if (is24Hour) "HH:mm" else "h:mm", now).toString(),
        seconds = ":%02d".format(now.get(Calendar.SECOND)),
        amPm = if (is24Hour) "" else DateFormat.format("a", now).toString(),
        // Weekday, day and month in the order and words of the device's language
        date = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMM"), now).toString(),
        hour = now.get(Calendar.HOUR_OF_DAY),
    )
}
