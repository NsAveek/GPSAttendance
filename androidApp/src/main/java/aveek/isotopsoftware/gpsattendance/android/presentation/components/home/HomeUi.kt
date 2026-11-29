package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.AccountAvatar
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.AttendanceRecordRow
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceRecordUi
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeIntent
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private val locationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

/** Connects the Home screen to its ViewModel. */
@Composable
fun HomeRoute(
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var askToEnableLocation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                HomeEffect.PromptEnableLocationServices -> askToEnableLocation = true
            }
        }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Android needs an Activity to ask for location, so the permission is requested here,
    // right when the employee taps Attend. Precision and the office radius are checked in shared code.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            viewModel.onIntent(HomeIntent.CheckIn)
        } else {
            // Denied, or only approximate allowed: once Android stops asking, only Settings can fix it
            val approximateOnly = grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = if (approximateOnly) {
                        "Precise location is needed to check in."
                    } else {
                        "Location access is needed to check in."
                    },
                    actionLabel = "Settings",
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

    HomeScreen(
        state = state,
        onCheckIn = {
            if (context.hasLocationPermission()) {
                viewModel.onIntent(HomeIntent.CheckIn)
            } else {
                permissionLauncher.launch(locationPermissions)
            }
        },
        onOpenProfile = onOpenProfile,
        onOpenHistory = onOpenHistory,
        snackbarHostState = snackbarHostState,
    )
}

// Precise location is required; asking again after an "Approximate" grant shows Android's
// upgrade-to-precise dialog
private fun Context.hasLocationPermission(): Boolean =
    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
private fun TurnOnLocationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Turn on location?") },
        text = { Text("Check-in needs your device's location. Open Location settings to turn it on?") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Yes") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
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
    onCheckIn: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenHistory: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text("GPS Attendance") }) },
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
            item { CheckInCard(state = state, onCheckIn = onCheckIn) }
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
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Open profile")
        }
    }
}

@Composable
private fun CheckInCard(state: HomeState, onCheckIn: () -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Icon(
                imageVector = if (state.checkedInToday) Icons.Filled.CheckCircle else Icons.Filled.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Text("Today", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(state.todayStatus, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                state.checkInHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onCheckIn,
                enabled = state.canCheckIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                if (state.isCheckingIn) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(if (state.checkedInToday) "Checked in" else "Attend")
                }
            }
        }
    }
}

@Composable
private fun RecentAttendance(records: List<AttendanceRecordUi>, onSeeAll: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "Recent attendance",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            TextButton(onClick = onSeeAll) { Text("See all") }
        }
        if (records.isEmpty()) {
            Text(
                "No check-ins yet.",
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
private fun HomeScreenPreview() {
    GPSAttendanceTheme(darkTheme = false) {
        HomeScreen(
            state = HomeState(
                userName = "Emily Johnson",
                email = "emily.johnson@x.dummyjson.com",
                initials = "EJ",
                recentRecords = listOf(
                    AttendanceRecordUi("1", "Fri, 27 Nov 2026", "08:57", "Head Office", "18 m from office"),
                ),
            ),
            onCheckIn = {},
            onOpenProfile = {},
            onOpenHistory = {},
        )
    }
}
