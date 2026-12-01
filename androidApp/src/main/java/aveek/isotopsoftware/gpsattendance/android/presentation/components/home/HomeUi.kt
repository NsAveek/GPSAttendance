package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.AccountAvatar
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.AttendanceRecordRow
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.PreviewAttendanceRecord
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceRecordUi
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeAction
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeIntent
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.IdentityFailure
import aveek.isotopsoftware.gpsattendance.attendance.presentation.PresenceStatus
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyle
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import aveek.isotopsoftware.gpsattendance.android.R
import androidx.compose.ui.res.stringResource
import aveek.isotopsoftware.gpsattendance.android.presentation.text.asString
import aveek.isotopsoftware.gpsattendance.android.presentation.text.resolve
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import android.os.Build
import aveek.isotopsoftware.gpsattendance.android.presentation.components.timeline.TodayTimelineCard

private val locationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

// The "ready to check in" card. The fill is dark enough for white text (WCAG AA, 4.5:1);
// the brighter green is used only for the glowing halo around it.
private val ReadyGreenTop = Color(0xFF1A7A3D)
private val ReadyGreenBottom = Color(0xFF145C2E)
private val ReadyGlow = Color(0xFF2EB85C)

/** Connects the Home screen to its ViewModel and to Android's location and fingerprint APIs. */
@Composable
fun HomeRoute(
    clockStyle: ClockStyle,
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onChooseOffice: () -> Unit,
    onOpenTimeline: () -> Unit,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var askToEnableLocation by rememberSaveable { mutableStateOf(false) }
    var confirmCheckOut by rememberSaveable { mutableStateOf(false) }
    var explainBackgroundLocation by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // "Allow all the time": on Android 11+ the system opens the app's location settings for it
    val backgroundLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.onIntent(HomeIntent.RefreshTracking)
        if (!granted) {
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(R.string.background_location_denied),
                    actionLabel = context.getString(R.string.common_settings),
                )
                if (result == SnackbarResult.ActionPerformed) context.openAppSettings()
            }
        }
    }

    fun requestBackgroundLocation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        } else {
            // Before Android 10 the foreground permission covers the background too
            viewModel.onIntent(HomeIntent.RefreshTracking)
        }
    }

    // Check the location only while Home is on screen; coming back from Settings re-checks it
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onIntent(HomeIntent.ScreenVisible) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onIntent(HomeIntent.ScreenHidden) }

    fun startIdentityCheck() {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            viewModel.onIntent(HomeIntent.IdentityNotVerified(IdentityFailure.UNAVAILABLE))
            return
        }
        activity.verifyIdentity { failure ->
            viewModel.onIntent(
                if (failure == null) HomeIntent.IdentityVerified else HomeIntent.IdentityNotVerified(failure)
            )
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.ShowMessage -> snackbarHostState.showSnackbar(context.resolve(effect.message))
                HomeEffect.PromptEnableLocationServices -> askToEnableLocation = true
                HomeEffect.RequestIdentityVerification -> startIdentityCheck()
                HomeEffect.ExplainBackgroundLocation -> explainBackgroundLocation = true
            }
        }
    }

    // Android needs an Activity to ask for location, so the permission is requested here.
    // Precision and the office radius are checked in shared code.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            viewModel.onIntent(HomeIntent.RefreshPresence)
        } else {
            // Denied, or only approximate allowed: once Android stops asking, only Settings can fix it
            val approximateOnly = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(
                        if (approximateOnly) R.string.home_precise_location_needed else R.string.home_location_needed
                    ),
                    actionLabel = context.getString(R.string.common_settings),
                )
                if (result == SnackbarResult.ActionPerformed) context.openAppSettings()
            }
        }
    }

    if (askToEnableLocation) {
        TurnOnLocationDialog(
            onConfirm = {
                askToEnableLocation = false
                context.openLocationSettings()
            },
            onDismiss = { askToEnableLocation = false },
        )
    }

    if (confirmCheckOut) {
        // Check-out can't be undone, so a stray tap mustn't end the day
        AlertDialog(
            onDismissRequest = { confirmCheckOut = false },
            title = { Text(stringResource(R.string.home_check_out_title)) },
            text = { Text(stringResource(R.string.home_check_out_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmCheckOut = false
                    viewModel.onIntent(HomeIntent.CheckOut)
                }) { Text(stringResource(R.string.home_check_out_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmCheckOut = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    if (explainBackgroundLocation) {
        AlertDialog(
            onDismissRequest = { explainBackgroundLocation = false },
            title = { Text(stringResource(R.string.background_location_title)) },
            text = { Text(stringResource(R.string.background_location_message)) },
            confirmButton = {
                TextButton(onClick = {
                    explainBackgroundLocation = false
                    requestBackgroundLocation()
                }) { Text(stringResource(R.string.background_location_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { explainBackgroundLocation = false }) { Text(stringResource(R.string.common_not_now)) }
            },
        )
    }

    HomeScreen(
        state = state,
        clockStyle = clockStyle,
        onPrimaryAction = { action ->
            when (action) {
                HomeAction.ATTEND -> viewModel.onIntent(HomeIntent.CheckIn)
                HomeAction.CHECK_OUT -> confirmCheckOut = true
                HomeAction.CHOOSE_OFFICE -> onChooseOffice()
                HomeAction.VERIFY_IDENTITY -> viewModel.onIntent(HomeIntent.VerifyIdentity)
                HomeAction.CHECK_AGAIN -> viewModel.onIntent(HomeIntent.RefreshPresence)
                HomeAction.ALLOW_LOCATION -> permissionLauncher.launch(locationPermissions)
                HomeAction.TURN_ON_LOCATION -> askToEnableLocation = true
                HomeAction.NO_ACTION -> Unit
            }
        },
        onOpenProfile = onOpenProfile,
        onOpenHistory = onOpenHistory,
        onOpenTimeline = onOpenTimeline,
        onAllowBackgroundLocation = { explainBackgroundLocation = true },
        snackbarHostState = snackbarHostState,
    )
}

@Composable
private fun TurnOnLocationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_turn_on_location_title)) },
        text = { Text(stringResource(R.string.home_turn_on_location_message)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.common_yes)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_not_now)) } },
    )
}

/** The system Location page; falls back to this app's settings if a device has none. */
private fun Context.openLocationSettings() {
    try {
        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        openAppSettings()
    }
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeState,
    clockStyle: ClockStyle,
    onPrimaryAction: (HomeAction) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTimeline: () -> Unit = {},
    onAllowBackgroundLocation: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item { AccountCard(state = state, onClick = onOpenProfile) }
            item { HomeClock(style = clockStyle) }
            item { CheckInCard(state = state, onPrimaryAction = onPrimaryAction) }
            state.timeline?.let { timeline ->
                item {
                    TodayTimelineCard(
                        timeline = timeline,
                        trackingNotice = state.trackingNotice,
                        showAllow = state.needsBackgroundLocation,
                        onOpen = onOpenTimeline,
                        onAllow = onAllowBackgroundLocation,
                    )
                }
            }
            item { RecentAttendance(records = state.recentRecords, onSeeAll = onOpenHistory) }
        }
    }
}

/** Account details at the top of Home; tapping opens Profile. */
@Composable
private fun AccountCard(state: HomeState, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
            AccountAvatar(initials = state.initials)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(state.userName, style = MaterialTheme.typography.titleMedium)
                Text(
                    state.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.home_open_profile))
        }
    }
}

/**
 * Today's check-in. Turns a glowing green once the employee is at the office and has confirmed
 * their identity; only then is Attend enabled.
 */
@Composable
private fun CheckInCard(state: HomeState, onPrimaryAction: (HomeAction) -> Unit) {
    val ready = state.isReadyToCheckIn
    val glowAlpha = if (ready) {
        val transition = rememberInfiniteTransition(label = "readyGlow")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 1_200), RepeatMode.Reverse),
            label = "readyGlowAlpha",
        ).value
    } else {
        0f
    }
    val contentColor by animateColorAsState(
        targetValue = if (ready) Color.White else MaterialTheme.colorScheme.onSurface,
        label = "cardContent",
    )
    val shape = RoundedCornerShape(16.dp)

    Box(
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
                            cornerRadius = CornerRadius(16.dp.toPx() + spread),
                        )
                    }
                }
            },
    ) {
        ElevatedCard(
            shape = shape,
            colors = if (ready) {
                CardDefaults.elevatedCardColors(containerColor = Color.Transparent)
            } else {
                CardDefaults.elevatedCardColors()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (ready) {
                            Modifier.background(Brush.verticalGradient(listOf(ReadyGreenTop, ReadyGreenBottom)), shape)
                        } else {
                            Modifier
                        }
                    )
                    .padding(20.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides contentColor) {
                    CardIcon(state = state, ready = ready)
                    Text(
                        stringResource(if (ready) R.string.home_identity_confirmed else R.string.home_today),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (ready) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        // Announced by TalkBack when it changes to "Identity confirmed"
                        modifier = if (ready) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
                    )
                    Text(
                        text = (if (state.checkedInToday) state.todayStatus else state.presenceMessage).asString(),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        color = contentColor,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    val hint = state.checkInHint
                    if (!state.checkedInToday && !ready && hint != null) {
                        Text(
                            hint.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = { onPrimaryAction(state.primaryAction) },
                        enabled = state.primaryActionEnabled,
                        colors = if (ready) {
                            ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = ReadyGreenBottom)
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = if (ready) ReadyGreenBottom else MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Text(state.primaryActionLabel.asString())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardIcon(state: HomeState, ready: Boolean) {
    val tint = if (ready) Color.White else MaterialTheme.colorScheme.primary
    val modifier = Modifier.size(40.dp)
    when {
        state.checkedInToday || ready -> Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = tint, modifier = modifier)
        state.presence == PresenceStatus.NO_OFFICE ->
            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = tint, modifier = modifier)
        state.presence == PresenceStatus.CHECKING || state.isRefreshingPresence ->
            CircularProgressIndicator(strokeWidth = 3.dp, modifier = modifier)
        state.presence == PresenceStatus.AT_OFFICE -> Icon(Icons.Filled.Lock, contentDescription = null, tint = tint, modifier = modifier)
        state.presence == PresenceStatus.LOCATION_PROBLEM ->
            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = modifier)
        else -> Icon(Icons.Filled.LocationOn, contentDescription = null, tint = tint, modifier = modifier)
    }
}

@Composable
private fun RecentAttendance(records: List<AttendanceRecordUi>, onSeeAll: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.home_recent_attendance),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            TextButton(onClick = onSeeAll) { Text(stringResource(R.string.home_see_all)) }
        }
        if (records.isEmpty()) {
            Text(
                stringResource(R.string.home_no_check_ins),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                records.forEachIndexed { index, record ->
                    if (index > 0) HorizontalDivider()
                    AttendanceRecordRow(record)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenReadyPreview() {
    GPSAttendanceTheme(darkTheme = false) {
        HomeScreen(
            state = HomeState(
                userName = "Emily Johnson",
                email = "emily.johnson@x.dummyjson.com",
                initials = "EJ",
                presence = PresenceStatus.AT_OFFICE,
                presenceMessage = UiText(AttendanceText.PRESENCE_AT_OFFICE, TextArg.Plain("Head Office")),
                identityVerified = true,
                recentRecords = listOf(
                    PreviewAttendanceRecord,
                ),
            ),
            clockStyle = ClockStyle.DIGITAL,
            onPrimaryAction = {},
            onOpenProfile = {},
            onOpenHistory = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenAwayPreview() {
    GPSAttendanceTheme(darkTheme = true) {
        HomeScreen(
            state = HomeState(
                userName = "Emily Johnson",
                email = "emily.johnson@x.dummyjson.com",
                initials = "EJ",
                presence = PresenceStatus.AWAY,
                presenceMessage = UiText(AttendanceText.PRESENCE_AWAY, TextArg.Number(240), TextArg.Plain("Head Office")),
                checkInHint = UiText(AttendanceText.CHECK_IN_HINT, TextArg.Number(100), TextArg.Plain("Head Office")),
            ),
            clockStyle = ClockStyle.ANALOG,
            onPrimaryAction = {},
            onOpenProfile = {},
            onOpenHistory = {},
        )
    }
}

