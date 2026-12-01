package aveek.isotopsoftware.gpsattendance.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import aveek.isotopsoftware.gpsattendance.profile.domain.HomeLayout
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveHomeLayoutUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.SetHomeLayoutUseCase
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

/** One Home layout in Settings, with a line on what it shows. */
data class HomeLayoutOptionUi(
    val layout: HomeLayout,
    val label: UiText,
    val description: UiText,
    val selected: Boolean,
)

data class ProfileState(
    val userName: String = "",
    val email: String = "",
    val username: String = "",
    val initials: String = "",
    val avatarUrl: String? = null,
    val themeOptions: List<ThemeOptionUi> = themeOptionsFor(ThemeMode.SYSTEM),
    val layoutOptions: List<HomeLayoutOptionUi> = layoutOptionsFor(HomeLayout.STATUS_HERO),
)

sealed interface ProfileIntent {
    data class SelectTheme(val mode: ThemeMode) : ProfileIntent
    data class SelectHomeLayout(val layout: HomeLayout) : ProfileIntent
    data object SignOut : ProfileIntent
}

/** Profile screen (MVI): account details plus settings (theme, Home layout) and sign-out. */
class ProfileViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeThemeMode: ObserveThemeModeUseCase,
    observeHomeLayout: ObserveHomeLayoutUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    private val setHomeLayout: SetHomeLayoutUseCase,
    private val signOut: SignOutUseCase,
) : ViewModel() {

    private val mutableState = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(observeSignedInUser(), observeThemeMode(), observeHomeLayout()) { user, mode, layout ->
                Triple(user, mode, layout)
            }.collect { (user, mode, layout) -> mutableState.update { reduceProfile(it, user, mode, layout) } }
        }
    }

    fun onIntent(intent: ProfileIntent) {
        when (intent) {
            is ProfileIntent.SelectTheme -> setThemeMode(intent.mode)
            is ProfileIntent.SelectHomeLayout -> setHomeLayout(intent.layout)
            ProfileIntent.SignOut -> signOut()
        }
    }
}

internal fun reduceProfile(
    state: ProfileState,
    user: SignedInUser?,
    mode: ThemeMode,
    homeLayout: HomeLayout,
): ProfileState =
    state.copy(
        userName = user?.displayName.orEmpty(),
        email = user?.email.orEmpty(),
        username = user?.username.orEmpty(),
        initials = user?.initials.orEmpty(),
        avatarUrl = user?.avatarUrl,
        themeOptions = themeOptionsFor(mode),
        layoutOptions = layoutOptionsFor(homeLayout),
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

internal fun layoutOptionsFor(selected: HomeLayout): List<HomeLayoutOptionUi> = HomeLayout.entries.map { layout ->
    val (label, description) = when (layout) {
        HomeLayout.STATUS_HERO -> ProfileText.LAYOUT_STATUS_HERO to ProfileText.LAYOUT_STATUS_HERO_DESCRIPTION
        HomeLayout.WORKDAY_RING -> ProfileText.LAYOUT_WORKDAY_RING to ProfileText.LAYOUT_WORKDAY_RING_DESCRIPTION
        HomeLayout.TIMELINE_FIRST -> ProfileText.LAYOUT_TIMELINE_FIRST to ProfileText.LAYOUT_TIMELINE_FIRST_DESCRIPTION
    }
    HomeLayoutOptionUi(layout = layout, label = UiText(label), description = UiText(description), selected = layout == selected)
}
