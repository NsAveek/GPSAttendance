package aveek.isotopsoftware.gpsattendance.android.presentation.components.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceRecordUi
import aveek.isotopsoftware.gpsattendance.android.R
import androidx.compose.ui.res.stringResource
import aveek.isotopsoftware.gpsattendance.android.presentation.text.asString
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText

@Composable
fun AttendanceRecordRow(record: AttendanceRecordUi, modifier: Modifier = Modifier) {
    ListItem(
        modifier = modifier,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        leadingContent = {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        headlineContent = { Text(record.dateLabel.asString()) },
        supportingContent = {
            Text(stringResource(R.string.record_supporting, record.officeName, record.distanceLabel.asString()))
        },
        trailingContent = { Text(record.timeLabel.asString(), style = MaterialTheme.typography.titleMedium) },
    )
}

private const val PREVIEW_CHECK_IN_MILLIS = 1_795_741_020_000L // 27 Nov 2026, 08:57 (UTC+8)

/** Sample row for Compose previews. */
internal val PreviewAttendanceRecord = AttendanceRecordUi(
    id = "1",
    dateLabel = UiText(AttendanceText.RECORD_DATE, TextArg.Date(PREVIEW_CHECK_IN_MILLIS)),
    timeLabel = UiText(
        AttendanceText.RECORD_TIME_IN_OUT,
        TextArg.Time(PREVIEW_CHECK_IN_MILLIS),
        TextArg.Time(PREVIEW_CHECK_IN_MILLIS + 9 * 60 * 60 * 1000L),
    ),
    officeName = "Head Office",
    distanceLabel = UiText(AttendanceText.RECORD_DISTANCE, TextArg.Number(18)),
)
