package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import aveek.isotopsoftware.gpsattendance.android.R
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.AccountAvatar
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.AttendanceRecordRow
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.DayTimelineBar
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.DayTimelineList
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.StatTile
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.TimelineLegend
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.TodayTimelineCard
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.TrackingNotice
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.awayColor
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.inOfficeColor
import aveek.isotopsoftware.gpsattendance.android.presentation.text.asString
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.ReadyGlow
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.ReadyGreenBottom
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.ReadyGreenTop
import aveek.isotopsoftware.gpsattendance.attendance.presentation.DayTimelineUi
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeAction
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.StatusTone
import aveek.isotopsoftware.gpsattendance.attendance.presentation.TimelineMarkerKind
import kotlin.math.cos
import kotlin.math.sin

/** Everything a Home layout can ask for. */
data class HomeActions(
    val onPrimaryAction: (HomeAction) -> Unit,
    val onOpenProfile: () -> Unit,
    val onOpenHistory: () -> Unit,
    val onOpenTimeline: () -> Unit,
    val onAllowBackgroundLocation: () -> Unit,
)

private val Pill = RoundedCornerShape(percent = 50)

// ---------------------------------------------------------------- Status colours

/** Status colours for a strong surface (the status card). */
private data class ToneColors(val container: Color, val content: Color, val dot: Color)

@Composable
private fun heroColors(tone: StatusTone): ToneColors {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        StatusTone.READY, StatusTone.IN_OFFICE -> ToneColors(ReadyGreenBottom, Color.White, Color(0xFF7EE2A1))
        StatusTone.AWAY -> ToneColors(scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary)
        StatusTone.PROBLEM -> ToneColors(scheme.errorContainer, scheme.onErrorContainer, scheme.error)
        StatusTone.DONE, StatusTone.NEUTRAL -> ToneColors(scheme.surfaceVariant, scheme.onSurface, scheme.outline)
    }
}

/** Status colours for a small chip or dot. */
@Composable
private fun chipColors(tone: StatusTone): ToneColors {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    return when (tone) {
        StatusTone.READY, StatusTone.IN_OFFICE -> if (dark) {
            ToneColors(Color(0xFF1D3B27), Color(0xFF9BE3B3), inOfficeColor())
        } else {
            ToneColors(Color(0xFFE3F1E8), ReadyGreenBottom, inOfficeColor())
        }
        StatusTone.AWAY -> ToneColors(scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary)
        StatusTone.PROBLEM -> ToneColors(scheme.errorContainer, scheme.onErrorContainer, scheme.error)
        StatusTone.DONE, StatusTone.NEUTRAL -> ToneColors(scheme.surfaceVariant, scheme.onSurfaceVariant, scheme.outline)
    }
}

/** "In office since 13:36" in a pill, read out by TalkBack when it changes. */
@Composable
private fun StatusChip(state: HomeState, modifier: Modifier = Modifier) {
    val colors = chipColors(state.statusTone)
    Surface(shape = Pill, color = colors.container, contentColor = colors.content, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(colors.dot, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                state.statusTitle.asString(),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** The card's main button, as decided by the shared state. Green when Attend is ready. */
@Composable
private fun PrimaryActionButton(
    state: HomeState,
    onPrimaryAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    colors: ButtonColors? = null,
) {
    val buttonColors = colors ?: if (state.isReadyToCheckIn) {
        ButtonDefaults.buttonColors(containerColor = ReadyGreenTop, contentColor = Color.White)
    } else {
        ButtonDefaults.buttonColors()
    }
    Button(
        onClick = { onPrimaryAction(state.primaryAction) },
        enabled = state.primaryActionEnabled,
        shape = Pill,
        colors = buttonColors,
        modifier = modifier.height(height),
    ) {
        if (state.isBusy) {
            CircularProgressIndicator(strokeWidth = 2.dp, color = buttonColors.contentColor, modifier = Modifier.size(20.dp))
        } else {
            Text(state.primaryActionLabel.asString(), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun greeting(state: HomeState, clock: ClockText): String {
    val firstName = state.userName.substringBefore(' ').ifBlank { state.userName }
    val res = when {
        clock.hour < 12 -> R.string.home_greeting_morning
        clock.hour < 17 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    return stringResource(res, firstName)
}

@Composable
private fun dateAndOffice(state: HomeState, clock: ClockText): String =
    state.officeName?.let { stringResource(R.string.home_date_office, clock.date, it) } ?: clock.date

// ---------------------------------------------------------------- A · Status card

/** A big status card with the clock and the main button, then today's time and recent days. */
@Composable
fun StatusHeroHome(state: HomeState, actions: HomeActions, contentPadding: PaddingValues) {
    val clock = rememberClockText()
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccountAvatar(initials = state.initials)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(greeting(state, clock), style = MaterialTheme.typography.titleMedium)
                    Text(
                        dateAndOffice(state, clock),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = actions.onOpenProfile) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.home_open_profile))
                }
            }
        }
        item { StatusHeroCard(state, clock, actions.onPrimaryAction) }
        state.timeline?.let { timeline ->
            item {
                TodayTimelineCard(
                    timeline = timeline,
                    trackingNotice = state.trackingNotice,
                    showAllow = state.needsBackgroundLocation,
                    onOpen = actions.onOpenTimeline,
                    onAllow = actions.onAllowBackgroundLocation,
                )
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_recent),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                TextButton(onClick = actions.onOpenHistory) { Text(stringResource(R.string.home_see_all)) }
            }
        }
        if (state.recentRecords.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.home_no_check_ins),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            state.recentRecords.take(3).forEachIndexed { index, record ->
                item(key = record.id) {
                    Column {
                        if (index > 0) HorizontalDivider()
                        AttendanceRecordRow(record)
                    }
                }
            }
        }
    }
}

/** Status, live clock, progress through the office day and the main button. Glows when ready. */
@Composable
private fun StatusHeroCard(state: HomeState, clock: ClockText, onPrimaryAction: (HomeAction) -> Unit) {
    val tone = state.statusTone
    val colors = heroColors(tone)
    val strong = tone == StatusTone.READY || tone == StatusTone.IN_OFFICE
    val glowAlpha = if (tone == StatusTone.READY) {
        rememberInfiniteTransition(label = "readyGlow").animateFloat(
            initialValue = 0.35f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 1_200), RepeatMode.Reverse),
            label = "readyGlowAlpha",
        ).value
    } else {
        0f
    }
    val shape = RoundedCornerShape(24.dp)
    val background = if (tone == StatusTone.READY) {
        Modifier.background(Brush.verticalGradient(listOf(ReadyGreenTop, ReadyGreenBottom)), shape)
    } else {
        Modifier.background(colors.container, shape)
    }
    val clockDescription = stringResource(R.string.home_clock_description, "${clock.time} ${clock.amPm}".trim())

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                if (glowAlpha > 0f) {
                    // A soft halo: three widening outlines that fade out
                    for (ring in 1..3) {
                        val spread = ring * 5.dp.toPx()
                        drawRoundRect(
                            color = ReadyGlow.copy(alpha = glowAlpha * (0.45f - ring * 0.12f)),
                            topLeft = Offset(-spread, -spread),
                            size = Size(size.width + spread * 2, size.height + spread * 2),
                            cornerRadius = CornerRadius(24.dp.toPx() + spread),
                        )
                    }
                }
            }
            .clip(shape)
            .then(background)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = Pill,
                color = if (strong) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                contentColor = colors.content,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    if (tone == StatusTone.PROBLEM) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = colors.dot, modifier = Modifier.size(16.dp))
                    } else {
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(colors.dot, CircleShape)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        state.statusTitle.asString(),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = clockDescription },
        ) {
            Text(clock.time, style = MaterialTheme.typography.displayLarge, color = colors.content)
            Text(
                listOf(clock.seconds, clock.amPm).filter { it.isNotEmpty() }.joinToString(" "),
                style = MaterialTheme.typography.titleMedium,
                color = colors.content.copy(alpha = 0.8f),
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
        }
        val timeline = state.timeline
        if (timeline != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(
                        stringResource(R.string.home_in_office_amount, timeline.inOfficeTotal.asString()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.content,
                        modifier = Modifier.weight(1f),
                    )
                    Text(timeline.workdayLength.asString(), style = MaterialTheme.typography.bodyMedium, color = colors.content.copy(alpha = 0.85f))
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(Pill)
                        .background(colors.content.copy(alpha = 0.2f))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(timeline.workdayProgress)
                            .height(8.dp)
                            .clip(Pill)
                            .background(colors.dot)
                    )
                }
                state.statusDetail?.let {
                    Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = colors.content.copy(alpha = 0.85f))
                }
            }
        } else {
            state.statusDetail?.let {
                Text(it.asString(), style = MaterialTheme.typography.bodyMedium, color = colors.content.copy(alpha = 0.85f))
            }
        }
        PrimaryActionButton(
            state = state,
            onPrimaryAction = onPrimaryAction,
            height = 52.dp,
            colors = if (strong) ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = ReadyGreenBottom) else null,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------- B · Workday ring

/** The office day as a ring, today's totals, and the main button at the bottom. */
@Composable
fun WorkdayRingHome(state: HomeState, actions: HomeActions, contentPadding: PaddingValues) {
    val clock = rememberClockText()
    val timeline = state.timeline
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_open_profile), onClick = actions.onOpenProfile),
            ) {
                AccountAvatar(initials = state.initials)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(state.userName, style = MaterialTheme.typography.titleMedium)
                    Text(dateAndOffice(state, clock), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = actions.onOpenHistory) {
                Icon(Icons.Filled.DateRange, contentDescription = stringResource(R.string.home_history))
            }
        }
        Spacer(Modifier.height(24.dp))
        StatusChip(state)
        Spacer(Modifier.height(16.dp))
        WorkdayRing(state, timeline, clock)
        if (timeline != null) {
            Spacer(Modifier.height(8.dp))
            TimelineLegend()
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                state.checkedInAtMillis?.let {
                    StatTile(stringResource(R.string.home_tile_checked_in), timeline.entries.first().time.asString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                }
                StatTile(stringResource(R.string.timeline_away), timeline.awayTotal.asString(), awayColor(), Modifier.weight(1f))
                StatTile(stringResource(R.string.home_tile_day_ends), timeline.dayEnds.asString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
            TextButton(onClick = actions.onOpenTimeline, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.home_view_timeline))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            state.trackingNotice?.let { TrackingNotice(it, state.needsBackgroundLocation, actions.onAllowBackgroundLocation) }
        }
    }
}

/**
 * The office day (from the timeline's start to its end) as a ring: green in the office, striped
 * away, a dot for now. Before check-in: an empty ring with the clock in the middle.
 */
@Composable
private fun WorkdayRing(state: HomeState, timeline: DayTimelineUi?, clock: ClockText) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val inOffice = inOfficeColor()
    val away = awayColor()
    val now = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val summary = timeline?.totals?.asString().orEmpty()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (timeline != null) {
            Text(
                "${timeline.rangeEnd.asString()} | ${timeline.rangeStart.asString()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(280.dp)) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { if (summary.isNotEmpty()) contentDescription = summary },
            ) {
                val stroke = 18.dp.toPx()
                val inset = stroke / 2 + 2.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                timeline?.segments?.forEach { segment ->
                    val start = -90f + segment.startFraction * 360f
                    val sweep = (segment.endFraction - segment.startFraction) * 360f
                    if (segment.inOffice) {
                        drawArc(inOffice, start, sweep, false, topLeft, arcSize, style = Stroke(stroke))
                    } else {
                        drawArc(away.copy(alpha = 0.25f), start, sweep, false, topLeft, arcSize, style = Stroke(stroke))
                        drawArc(
                            away, start, sweep, false, topLeft, arcSize,
                            style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))),
                        )
                    }
                }
                timeline?.markers?.firstOrNull { it.kind == TimelineMarkerKind.NOW }?.let { marker ->
                    val angle = Math.toRadians((-90.0 + marker.fraction * 360.0))
                    val radius = arcSize.width / 2
                    val center = Offset(size.width / 2 + radius * cos(angle).toFloat(), size.height / 2 + radius * sin(angle).toFloat())
                    drawCircle(surface, radius = 11.dp.toPx(), center = center)
                    drawCircle(now, radius = 7.dp.toPx(), center = center)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (timeline != null) {
                    Text(stringResource(R.string.home_in_office_today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(timeline.inOfficeTotal.asString(), style = MaterialTheme.typography.displaySmall)
                    Text(
                        stringResource(R.string.home_its_now, "${clock.time} ${clock.amPm}".trim()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("${clock.time} ${clock.amPm}".trim(), style = MaterialTheme.typography.displayMedium)
                    Text(stringResource(R.string.home_not_checked_in), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (timeline == null) {
            state.statusDetail?.let {
                Text(
                    it.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** Bottom of the ring layout: where the employee is, and the main button within thumb reach. */
@Composable
fun WorkdayRingBottomBar(state: HomeState, onPrimaryAction: (HomeAction) -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        state.officeName?.let { office ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = chipColors(state.statusTone).dot, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(office, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        PrimaryActionButton(state, onPrimaryAction, modifier = Modifier.fillMaxWidth())
    }
}

// ---------------------------------------------------------------- C · Timeline first

/** Today's timeline up front, with the main button in a bar at the bottom. */
@Composable
fun TimelineFirstHome(state: HomeState, actions: HomeActions, contentPadding: PaddingValues) {
    val clock = rememberClockText()
    val timeline = state.timeline
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(dateAndOffice(state, clock), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        stringResource(R.string.home_today),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                IconButton(onClick = actions.onOpenProfile, modifier = Modifier.size(48.dp)) {
                    AccountAvatar(initials = state.initials, size = 44.dp)
                }
            }
        }
        if (timeline != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(stringResource(R.string.timeline_in_office), timeline.inOfficeTotal.asString(), inOfficeColor(), Modifier.weight(1f))
                    StatTile(stringResource(R.string.timeline_away), timeline.awayTotal.asString(), awayColor(), Modifier.weight(1f))
                    StatTile(stringResource(R.string.home_tile_day_ends), timeline.dayEnds.asString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                }
            }
            item { DayTimelineBar(timeline) }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    onClick = actions.onOpenTimeline,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    DayTimelineList(timeline.entries, modifier = Modifier.padding(16.dp))
                }
            }
            state.trackingNotice?.let { notice ->
                item { TrackingNotice(notice, state.needsBackgroundLocation, actions.onAllowBackgroundLocation) }
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text("${clock.time} ${clock.amPm}".trim(), style = MaterialTheme.typography.displaySmall)
                        Text(
                            stringResource(R.string.timeline_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        item {
            TextButton(onClick = actions.onOpenHistory) {
                Text(stringResource(R.string.home_history))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Bottom of the timeline layout: the status in a line, and the main button beside it. */
@Composable
fun TimelineFirstBottomBar(state: HomeState, onPrimaryAction: (HomeAction) -> Unit) {
    val colors = chipColors(state.statusTone)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(colors.dot, CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        state.statusTitle.asString(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                state.statusDetail?.let {
                    Text(
                        it.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            PrimaryActionButton(state, onPrimaryAction, height = 52.dp)
        }
    }
}
