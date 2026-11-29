package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyle
import kotlinx.coroutines.delay
import java.util.Calendar
import aveek.isotopsoftware.gpsattendance.android.R
import androidx.compose.ui.res.stringResource
import java.util.Locale

/** The current time, updated at the start of every second. */
@Composable
private fun rememberCurrentTime(): Calendar {
    val now by produceState(initialValue = Calendar.getInstance()) {
        while (true) {
            val calendar = Calendar.getInstance()
            value = calendar
            delay(1_000L - calendar.get(Calendar.MILLISECOND))
        }
    }
    return now
}

/** Home's clock, digital or analog as chosen in Profile › Settings. */
@Composable
fun HomeClock(style: ClockStyle, modifier: Modifier = Modifier) {
    val now = rememberCurrentTime()
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val time = DateFormat.format(if (is24Hour) "HH:mm" else "h:mm", now).toString()
    val amPm = if (is24Hour) "" else DateFormat.format("a", now).toString()
    // Weekday, day and month in the order and words of the device's language
    val date = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now).toString()
    val description = stringResource(R.string.home_clock_description, "$time $amPm".trim(), date)

    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                },
        ) {
            when (style) {
                ClockStyle.DIGITAL -> Row(verticalAlignment = Alignment.Bottom) {
                    Text(time, style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = buildString {
                            append(":%02d".format(now.get(Calendar.SECOND)))
                            if (amPm.isNotEmpty()) append(" $amPm")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                    )
                }
                ClockStyle.ANALOG -> AnalogClockFace(now = now, modifier = Modifier.size(168.dp))
            }
            Text(date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AnalogClockFace(now: Calendar, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    val hands = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val seconds = now.get(Calendar.SECOND)
    val minutes = now.get(Calendar.MINUTE) + seconds / 60f
    val hours = now.get(Calendar.HOUR) + minutes / 60f

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2
        drawCircle(color = outline, radius = radius, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
        // Hour marks, longer at 12, 3, 6 and 9
        for (mark in 0 until 12) {
            rotate(degrees = mark * 30f) {
                val length = if (mark % 3 == 0) 14.dp.toPx() else 7.dp.toPx()
                drawLine(
                    color = outline,
                    start = Offset(center.x, center.y - radius + 6.dp.toPx()),
                    end = Offset(center.x, center.y - radius + 6.dp.toPx() + length),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        drawHand(angle = hours * 30f, length = radius * 0.5f, width = 6.dp.toPx(), color = hands)
        drawHand(angle = minutes * 6f, length = radius * 0.75f, width = 4.dp.toPx(), color = hands)
        drawHand(angle = seconds * 6f, length = radius * 0.85f, width = 2.dp.toPx(), color = accent)
        drawCircle(color = accent, radius = 5.dp.toPx())
    }
}

private fun DrawScope.drawHand(angle: Float, length: Float, width: Float, color: androidx.compose.ui.graphics.Color) {
    rotate(degrees = angle) {
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - length),
            strokeWidth = width,
            cap = StrokeCap.Round,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeClockPreview() {
    GPSAttendanceTheme(darkTheme = false) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
            HomeClock(style = ClockStyle.DIGITAL)
            HomeClock(style = ClockStyle.ANALOG)
        }
    }
}
