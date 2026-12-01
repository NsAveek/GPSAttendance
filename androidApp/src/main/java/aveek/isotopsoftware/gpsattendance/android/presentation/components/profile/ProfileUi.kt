package aveek.isotopsoftware.gpsattendance.android.presentation.components.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aveek.isotopsoftware.gpsattendance.android.presentation.components.common.AccountAvatar
import aveek.isotopsoftware.gpsattendance.android.presentation.theme.GPSAttendanceTheme
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerViewModel
import aveek.isotopsoftware.gpsattendance.profile.domain.HomeLayout
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileIntent
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileState
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileViewModel
import org.koin.androidx.compose.koinViewModel
import aveek.isotopsoftware.gpsattendance.android.R
import androidx.compose.ui.res.stringResource
import aveek.isotopsoftware.gpsattendance.android.presentation.text.asString

/** Connects the Profile screen to its ViewModel. */
@Composable
fun ProfileRoute(
    onBack: () -> Unit,
    onOpenOfficePicker: () -> Unit,
    viewModel: ProfileViewModel = koinViewModel(),
    // Only for the Office row's current choice; the office belongs to the attendance feature
    officeViewModel: OfficePickerViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val officeState by officeViewModel.state.collectAsStateWithLifecycle()
    ProfileScreen(
        state = state,
        officeLabel = officeState.selectedOfficeName ?: stringResource(R.string.office_not_chosen),
        onBack = onBack,
        onOpenOfficePicker = onOpenOfficePicker,
        onSelectTheme = { viewModel.onIntent(ProfileIntent.SelectTheme(it)) },
        onSelectHomeLayout = { viewModel.onIntent(ProfileIntent.SelectHomeLayout(it)) },
        onSignOut = { viewModel.onIntent(ProfileIntent.SignOut) },
    )
}

/** Account details plus Settings (office, appearance, Home layout) and sign-out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileState,
    officeLabel: String,
    onBack: () -> Unit,
    onOpenOfficePicker: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectHomeLayout: (HomeLayout) -> Unit,
    onSignOut: () -> Unit,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AccountAvatar(initials = state.initials, size = 88.dp)
                    Text(state.userName, style = MaterialTheme.typography.headlineSmall)
                    Text(state.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.profile_username, state.username), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Text(
                    stringResource(R.string.profile_settings),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )
            }
            item {
                OutlinedCard(onClick = onOpenOfficePicker, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.profile_office), style = MaterialTheme.typography.titleSmall)
                            Text(
                                officeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.office_choose))
                    }
                }
            }
            item {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.selectableGroup()) {
                        Text(
                            stringResource(R.string.profile_appearance),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
                        )
                        state.themeOptions.forEach { option ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = option.selected,
                                        onClick = { onSelectTheme(option.mode) },
                                        role = Role.RadioButton,
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                RadioButton(selected = option.selected, onClick = null)
                                Spacer(Modifier.width(16.dp))
                                Text(option.label.asString(), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
            item {
                SettingsChoiceCard(
                    title = stringResource(R.string.profile_home_layout),
                    options = state.layoutOptions.map {
                        ChoiceOption(it.label.asString(), it.selected, it.description.asString()) { onSelectHomeLayout(it.layout) }
                    },
                )
            }
            item {
                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_sign_out))
                }
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.profile_sign_out_title)) },
            text = { Text(stringResource(R.string.profile_sign_out_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text(stringResource(R.string.profile_sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    GPSAttendanceTheme(darkTheme = true) {
        ProfileScreen(
            state = ProfileState(userName = "Emily Johnson", email = "emily.johnson@x.dummyjson.com", username = "emilys", initials = "EJ"),
            officeLabel = "Head Office",
            onBack = {},
            onOpenOfficePicker = {},
            onSelectTheme = {},
            onSelectHomeLayout = {},
            onSignOut = {},
        )
    }
}

private class ChoiceOption(
    val label: String,
    val selected: Boolean,
    val description: String? = null,
    val onSelect: () -> Unit,
)

/** A titled group of radio options, like Appearance. */
@Composable
private fun SettingsChoiceCard(title: String, options: List<ChoiceOption>) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.selectableGroup()) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
            )
            options.forEach { option ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = option.selected, onClick = option.onSelect, role = Role.RadioButton)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    RadioButton(selected = option.selected, onClick = null)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(option.label, style = MaterialTheme.typography.bodyLarge)
                        option.description?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
