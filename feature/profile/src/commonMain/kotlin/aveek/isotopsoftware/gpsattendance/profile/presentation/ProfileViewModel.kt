package aveek.isotopsoftware.gpsattendance.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SetThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SignOutUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ThemeOptionUi(val mode: ThemeMode, val label: String, val selected: Boolean)

data class ProfileState(
    val userName: String = "",
    val email: String = "",
    val username: String = "",
    val initials: String = "",
    val avatarUrl: String? = null,
    val themeOptions: List<ThemeOptionUi> = themeOptionsFor(ThemeMode.SYSTEM),
)

sealed interface ProfileIntent {
    data class SelectTheme(val mode: ThemeMode) : ProfileIntent
    data object SignOut : ProfileIntent
}

/** Profile screen (MVI): account details plus settings (theme) and sign-out. */
class ProfileViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeThemeMode: ObserveThemeModeUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    private val signOut: SignOutUseCase,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(observeSignedInUser(), observeThemeMode()) { user, mode -> user to mode }
                .collect { (user, mode) -> mutableState.update { reduceProfile(it, user, mode) } }
        }
    }

    fun onIntent(intent: ProfileIntent) {
        when (intent) {
            is ProfileIntent.SelectTheme -> setThemeMode(intent.mode)
            ProfileIntent.SignOut -> signOut()
        }
    }
}

internal fun reduceProfile(state: ProfileState, user: SignedInUser?, mode: ThemeMode): ProfileState =
    state.copy(
        userName = user?.displayName.orEmpty(),
        email = user?.email.orEmpty(),
        username = user?.username.orEmpty(),
        initials = user?.initials.orEmpty(),
        avatarUrl = user?.avatarUrl,
        themeOptions = themeOptionsFor(mode),
    )

internal fun themeOptionsFor(selected: ThemeMode): List<ThemeOptionUi> = ThemeMode.entries.map { mode ->
    ThemeOptionUi(
        mode = mode,
        label = when (mode) {
            ThemeMode.SYSTEM -> "System default"
            ThemeMode.LIGHT -> "Light"
            ThemeMode.DARK -> "Dark"
        },
        selected = mode == selected,
    )
}
