package aveek.isotopsoftware.gpsattendance.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyle
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveClockStyleUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SetClockStyleUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SetThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SignOutUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ThemeOptionUi(val mode: ThemeMode, val label: UiText, val selected: Boolean)

data class ClockOptionUi(val style: ClockStyle, val label: UiText, val selected: Boolean)

data class ProfileState(
    val userName: String = "",
    val email: String = "",
    val username: String = "",
    val initials: String = "",
    val avatarUrl: String? = null,
    val themeOptions: List<ThemeOptionUi> = themeOptionsFor(ThemeMode.SYSTEM),
    val clockOptions: List<ClockOptionUi> = clockOptionsFor(ClockStyle.DIGITAL),
)

sealed interface ProfileIntent {
    data class SelectTheme(val mode: ThemeMode) : ProfileIntent
    data class SelectClockStyle(val style: ClockStyle) : ProfileIntent
    data object SignOut : ProfileIntent
}

/** Profile screen (MVI): account details plus settings (theme, clock) and sign-out. */
class ProfileViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeThemeMode: ObserveThemeModeUseCase,
    observeClockStyle: ObserveClockStyleUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    private val setClockStyle: SetClockStyleUseCase,
    private val signOut: SignOutUseCase,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(observeSignedInUser(), observeThemeMode(), observeClockStyle()) { user, mode, clock ->
                Triple(user, mode, clock)
            }.collect { (user, mode, clock) -> mutableState.update { reduceProfile(it, user, mode, clock) } }
        }
    }

    fun onIntent(intent: ProfileIntent) {
        when (intent) {
            is ProfileIntent.SelectTheme -> setThemeMode(intent.mode)
            is ProfileIntent.SelectClockStyle -> setClockStyle(intent.style)
            ProfileIntent.SignOut -> signOut()
        }
    }
}

internal fun reduceProfile(
    state: ProfileState,
    user: SignedInUser?,
    mode: ThemeMode,
    clockStyle: ClockStyle,
): ProfileState =
    state.copy(
        userName = user?.displayName.orEmpty(),
        email = user?.email.orEmpty(),
        username = user?.username.orEmpty(),
        initials = user?.initials.orEmpty(),
        avatarUrl = user?.avatarUrl,
        themeOptions = themeOptionsFor(mode),
        clockOptions = clockOptionsFor(clockStyle),
    )

internal fun themeOptionsFor(selected: ThemeMode): List<ThemeOptionUi> = ThemeMode.entries.map { mode ->
    ThemeOptionUi(
        mode = mode,
        label = when (mode) {
            ThemeMode.SYSTEM -> UiText(ProfileText.THEME_SYSTEM)
            ThemeMode.LIGHT -> UiText(ProfileText.THEME_LIGHT)
            ThemeMode.DARK -> UiText(ProfileText.THEME_DARK)
        },
        selected = mode == selected,
    )
}

internal fun clockOptionsFor(selected: ClockStyle): List<ClockOptionUi> = ClockStyle.entries.map { style ->
    ClockOptionUi(
        style = style,
        label = when (style) {
            ClockStyle.DIGITAL -> UiText(ProfileText.CLOCK_DIGITAL)
            ClockStyle.ANALOG -> UiText(ProfileText.CLOCK_ANALOG)
        },
        selected = style == selected,
    )
}
