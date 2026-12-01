package aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import aveek.isotopsoftware.gpsattendance.android.R
import aveek.isotopsoftware.gpsattendance.android.presentation.text.asString
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.InOfficeDark
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.InOfficeLight
import aveek.isotopsoftware.gpsattendance.attendance.presentation.DayTimelineUi
import aveek.isotopsoftware.gpsattendance.attendance.presentation.TimelineEntryUi
import aveek.isotopsoftware.gpsattendance.attendance.presentation.TimelineMarkerKind
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import kotlin.math.roundToInt

/** Green for time in the office, following the app's light or dark theme. */
@Composable
fun inOfficeColor(): Color =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) InOfficeDark else InOfficeLight

/** Time away: the theme's tertiary colour, drawn striped so it doesn't rely on colour alone. */
@Composable
fun awayColor(): Color = MaterialTheme.colorScheme.tertiary

/**
 * Today on Home (status card layout): totals as tiles, the day bar, and a link to the full
 * timeline. While time away can't be counted, explains why and offers to fix it.
 */
@Composable
fun TodayTimelineCard(
    timeline: DayTimelineUi,
    trackingNotice: UiText?,
    showAllow: Boolean,
    onOpen: () -> Unit,
    onAllow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_today),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                TextButton(onClick = onOpen) {
                    Text(stringResource(R.string.home_timeline_link))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(stringResource(R.string.timeline_in_office), timeline.inOfficeTotal.asString(), inOfficeColor(), Modifier.weight(1f))
                StatTile(stringResource(R.string.timeline_away), timeline.awayTotal.asString(), awayColor(), Modifier.weight(1f))
                StatTile(stringResource(R.string.home_tile_lapses), timeline.lapseCount.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
            DayTimelineBar(timeline)
            if (trackingNotice != null) TrackingNotice(trackingNotice, showAllow, onAllow)
        }
    }
}

/** A small figure with its label, e.g. "Away · 1h 05m". */
@Composable
fun StatTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, maxLines = 1)
        }
    }
}

/** Why time away isn't counted, with a button to allow background location when that's the fix. */
@Composable
fun TrackingNotice(notice: UiText, showAllow: Boolean, onAllow: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            notice.asString(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (showAllow) {
            TextButton(onClick = onAllow) { Text(stringResource(R.string.timeline_allow)) }
        }
    }
}

/**
 * The working day as one bar: green while in the office, striped while away. Markers show
 * check-in, each time away and back, and check-out (or "now" while the day is running); hour
 * marks run underneath. TalkBack reads the totals.
 */
@Composable
fun DayTimelineBar(timeline: DayTimelineUi, modifier: Modifier = Modifier) {
    val inOffice = inOfficeColor()
    val away = awayColor()
    val track = MaterialTheme.colorScheme.surfaceVariant
    val strong = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val now = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val summary = timeline.totals.asString()
    val labels = timeline.markers.mapNotNull { marker -> marker.label?.let { marker.fraction to it.asString() } }
    val ticks = timeline.ticks.map { it.fraction to it.label.asString() }

    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = summary },
    ) {
        FractionLabels(labels, MaterialTheme.typography.labelMedium, strong)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp),
        ) {
            val barTop = 9.dp.toPx()
            val barHeight = 12.dp.toPx()
            val corner = CornerRadius(barHeight / 2)
            drawRoundRect(track, topLeft = Offset(0f, barTop), size = Size(size.width, barHeight), cornerRadius = corner)
            timeline.segments.forEach { segment ->
                val left = segment.startFraction * size.width
                val right = segment.endFraction * size.width
                if (right <= left) return@forEach
                if (segment.inOffice) {
                    drawRoundRect(
                        inOffice,
                        topLeft = Offset(left, barTop),
                        size = Size(right - left, barHeight),
                        cornerRadius = corner,
                    )
                } else {
                    drawAway(left, right, barTop, barHeight, away)
                }
            }
            timeline.markers.forEach { marker ->
                val x = marker.fraction * size.width
                when (marker.kind) {
                    TimelineMarkerKind.NOW -> {
                        drawLine(now, Offset(x, 2.dp.toPx()), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                        drawCircle(surface, radius = 6.dp.toPx(), center = Offset(x, barTop + barHeight / 2))
                        drawCircle(now, radius = 4.dp.toPx(), center = Offset(x, barTop + barHeight / 2))
                    }
                    TimelineMarkerKind.CHECK_IN, TimelineMarkerKind.CHECK_OUT -> drawPointer(x, strong, 7.dp.toPx())
                    TimelineMarkerKind.LEFT, TimelineMarkerKind.RETURNED -> drawPointer(x, muted, 5.dp.toPx())
                }
            }
        }
        FractionLabels(ticks, MaterialTheme.typography.labelSmall, muted)
    }
}

/** A small downward triangle above the bar. */
private fun DrawScope.drawPointer(x: Float, color: Color, width: Float) {
    val path = Path().apply {
        moveTo(x - width / 2, 0f)
        lineTo(x + width / 2, 0f)
        lineTo(x, width * 0.8f)
        close()
    }
    drawPath(path, color)
}

/** Time away: a light fill with diagonal stripes. */
private fun DrawScope.drawAway(left: Float, right: Float, top: Float, height: Float, color: Color) {
    clipRect(left, top, right, top + height) {
        drawRect(color.copy(alpha = 0.22f), topLeft = Offset(left, top), size = Size(right - left, height))
        val gap = 6.dp.toPx()
        var x = left - height
        while (x < right) {
            drawLine(color, Offset(x, top + height), Offset(x + height, top), strokeWidth = 1.5.dp.toPx())
            x += gap
        }
    }
}

/**
 * Text placed under or over a fraction of the width, kept inside the edges. A label that would
 * overlap the one before it is left out, so close markers never collide.
 */
@Composable
private fun FractionLabels(labels: List<Pair<Float, String>>, style: TextStyle, color: Color) {
    Layout(
        content = { labels.forEach { (_, text) -> Text(text, style = style, color = color, maxLines = 1) } },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val width = constraints.maxWidth
        val height = placeables.maxOfOrNull { it.height } ?: 0
        val gap = 4.dp.roundToPx()
        layout(width, height) {
            var lastRight = Int.MIN_VALUE
            placeables.forEachIndexed { index, placeable ->
                val center = (labels[index].first * width).roundToInt()
                val x = (center - placeable.width / 2).coerceIn(0, (width - placeable.width).coerceAtLeast(0))
                if (x >= lastRight + gap) {
                    placeable.placeRelative(x, 0)
                    lastRight = x + placeable.width
                }
            }
        }
    }
}

/** What the bar's colours mean. */
@Composable
fun TimelineLegend(modifier: Modifier = Modifier) {
    val inOffice = inOfficeColor()
    val away = awayColor()
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        LegendItem(stringResource(R.string.timeline_in_office)) {
            drawRoundRect(inOffice, cornerRadius = CornerRadius(size.height / 2))
        }
        LegendItem(stringResource(R.string.timeline_away)) {
            drawAway(0f, size.width, 0f, size.height, away)
        }
    }
}

@Composable
private fun LegendItem(label: String, swatch: DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 16.dp, height = 10.dp), onDraw = swatch)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The detailed day, top to bottom: each entry with its time, and how long the stretch after it
 * lasted. The line between entries is solid green in the office and dashed while away.
 */
@Composable
fun DayTimelineList(entries: List<TimelineEntryUi>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        entries.forEachIndexed { index, entry ->
            TimelineEntryRow(entry = entry, isLast = index == entries.lastIndex)
        }
    }
}

@Composable
private fun TimelineEntryRow(entry: TimelineEntryUi, isLast: Boolean) {
    val inOffice = inOfficeColor()
    val away = awayColor()
    val now = MaterialTheme.colorScheme.primary
    val strong = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val dotColor = when (entry.kind) {
        TimelineMarkerKind.CHECK_IN, TimelineMarkerKind.RETURNED -> inOffice
        TimelineMarkerKind.LEFT -> away
        TimelineMarkerKind.NOW -> now
        TimelineMarkerKind.CHECK_OUT -> strong
    }
    // The stretch after this entry: in the office unless the employee just left
    val lineAway = entry.kind == TimelineMarkerKind.LEFT

    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        Canvas(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight(),
        ) {
            val centerX = size.width / 2
            val dotY = 12.dp.toPx()
            if (!isLast) {
                drawLine(
                    color = if (lineAway) away else inOffice,
                    start = Offset(centerX, dotY),
                    end = Offset(centerX, size.height),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = if (lineAway) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())) else null,
                )
            }
            if (entry.kind == TimelineMarkerKind.LEFT || entry.kind == TimelineMarkerKind.NOW) {
                drawCircle(surface, radius = 6.dp.toPx(), center = Offset(centerX, dotY))
                drawCircle(dotColor, radius = 5.dp.toPx(), center = Offset(centerX, dotY), style = Stroke(2.dp.toPx()))
            } else {
                drawCircle(dotColor, radius = 6.dp.toPx(), center = Offset(centerX, dotY))
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, bottom = if (isLast) 0.dp else 20.dp)
                .semantics(mergeDescendants = true) {},
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.time.asString(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(72.dp))
                Text(entry.title.asString(), style = MaterialTheme.typography.bodyLarge)
            }
            entry.detail?.let { detail ->
                Text(
                    detail.asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 72.dp, top = 2.dp),
                )
            }
        }
    }
}
