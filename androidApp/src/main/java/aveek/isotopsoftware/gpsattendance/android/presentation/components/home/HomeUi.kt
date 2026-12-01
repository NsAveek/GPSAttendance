package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aveek.isotopsoftware.gpsattendance.android.R
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.PreviewAttendanceRecord
import aveek.isotopsoftware.gpsattendance.android.presentation.text.resolve
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeAction
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeIntent
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.IdentityFailure
import aveek.isotopsoftware.gpsattendance.attendance.presentation.PresenceStatus
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import aveek.isotopsoftware.gpsattendance.profile.domain.HomeLayout
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private val locationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)


/** Connects the Home screen to its ViewModel and to Android's location and fingerprint APIs. */
@Composable
fun HomeRoute(
    homeLayout: HomeLayout,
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
        homeLayout = homeLayout,
        actions = HomeActions(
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
        ),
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

/** Home in the layout chosen in Profile › Settings. The ring and timeline layouts keep the main button at the bottom. */
@Composable
fun HomeScreen(
    state: HomeState,
    homeLayout: HomeLayout,
    actions: HomeActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            when (homeLayout) {
                HomeLayout.STATUS_HERO -> Unit
                HomeLayout.WORKDAY_RING -> WorkdayRingBottomBar(state, actions.onPrimaryAction)
                HomeLayout.TIMELINE_FIRST -> TimelineFirstBottomBar(state, actions.onPrimaryAction)
            }
        },
    ) { innerPadding ->
        when (homeLayout) {
            HomeLayout.STATUS_HERO -> StatusHeroHome(state, actions, innerPadding)
            HomeLayout.WORKDAY_RING -> WorkdayRingHome(state, actions, innerPadding)
            HomeLayout.TIMELINE_FIRST -> TimelineFirstHome(state, actions, innerPadding)
        }
    }
}

private val previewActions = HomeActions({}, {}, {}, {}, {})

private val previewState = HomeState(
    userName = "Emily Johnson",
    email = "emily.johnson@x.dummyjson.com",
    initials = "EJ",
    officeName = "Head Office",
    presence = PresenceStatus.AT_OFFICE,
    presenceMessage = UiText(AttendanceText.PRESENCE_AT_OFFICE, TextArg.Plain("Head Office")),
    identityVerified = true,
    checkInHint = UiText(AttendanceText.CHECK_IN_HINT, TextArg.Number(100), TextArg.Plain("Head Office")),
    recentRecords = listOf(PreviewAttendanceRecord),
)

@Preview(showBackground = true, heightDp = 844)
@Composable
private fun StatusHeroReadyPreview() {
    GPSAttendanceTheme(darkTheme = false) {
        HomeScreen(previewState, HomeLayout.STATUS_HERO, previewActions)
    }
}

@Preview(showBackground = true, heightDp = 844)
@Composable
private fun WorkdayRingPreview() {
    GPSAttendanceTheme(darkTheme = true) {
        HomeScreen(previewState.copy(identityVerified = false), HomeLayout.WORKDAY_RING, previewActions)
    }
}

@Preview(showBackground = true, heightDp = 844)
@Composable
private fun TimelineFirstPreview() {
    GPSAttendanceTheme(darkTheme = false) {
        HomeScreen(previewState, HomeLayout.TIMELINE_FIRST, previewActions)
    }
}
