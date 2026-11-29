package aveek.isotopsoftware.gpsattendance.android.presentation.components.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficeOptionUi
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerIntent
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerViewModel
import org.koin.androidx.compose.koinViewModel

/** Settings › Office. Goes back once the choice is saved. */
@Composable
fun OfficePickerRoute(
    onBack: () -> Unit,
    onSaved: (message: String) -> Unit,
    viewModel: OfficePickerViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is OfficePickerEffect.OfficeSaved -> onSaved(effect.message)
                is OfficePickerEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    OfficePickerScreen(
        state = state,
        onBack = onBack,
        onSelect = { viewModel.onIntent(OfficePickerIntent.Select(it)) },
        onRetry = { viewModel.onIntent(OfficePickerIntent.Retry) },
        snackbarHostState = snackbarHostState,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficePickerScreen(
    state: OfficePickerState,
    onBack: () -> Unit,
    onSelect: (officeId: String) -> Unit,
    onRetry: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Office") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.errorMessage != null -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                ) {
                    Text(state.errorMessage, style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = onRetry) { Text("Try again") }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Text(
                            "Choose the office you check in at. Its location is saved on this phone and " +
                                "sent with every check-in.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.selectableGroup()) {
                                state.offices.forEachIndexed { index, office ->
                                    if (index > 0) HorizontalDivider()
                                    OfficeRow(office = office, onSelect = { onSelect(office.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficeRow(office: OfficeOptionUi, onSelect: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = office.isSelected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        RadioButton(selected = office.isSelected, onClick = null)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(office.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                office.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OfficePickerPreview() {
    GPSAttendanceTheme(darkTheme = false) {
        OfficePickerScreen(
            state = OfficePickerState(
                isLoading = false,
                offices = listOf(
                    OfficeOptionUi("hq", "Head Office", "3.1299, 101.6271 · within 100 m", isSelected = true),
                    OfficeOptionUi("klcc", "KLCC Branch", "3.1579, 101.7116 · within 100 m", isSelected = false),
                ),
                selectedOfficeName = "Head Office",
            ),
            onBack = {},
            onSelect = {},
            onRetry = {},
        )
    }
}
