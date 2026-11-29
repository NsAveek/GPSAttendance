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

@Composable
fun AttendanceRecordRow(record: AttendanceRecordUi, modifier: Modifier = Modifier) {
    ListItem(
        modifier = modifier,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        leadingContent = {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        headlineContent = { Text(record.dateLabel) },
        supportingContent = { Text("${record.officeName} · ${record.distanceLabel}") },
        trailingContent = { Text(record.timeLabel, style = MaterialTheme.typography.titleMedium) },
    )
}
