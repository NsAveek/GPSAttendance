package aveek.isotopsoftware.gpsattendance.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.HomeLayout
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveHomeLayoutUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ObserveThemeModeUseCase
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** App-wide state: which part of the app to show, its theme, and the Home layout. */
data class AppState(
    val isSignedIn: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val homeLayout: HomeLayout = HomeLayout.STATUS_HERO,
)

/**
 * Root ViewModel for both apps. Signing in or out changes [AppState.isSignedIn], and the apps
 * swap between the sign-in screens and the signed-in screens from it, so no screen navigates
 * across that boundary itself.
 */
class AppViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeThemeMode: ObserveThemeModeUseCase,
    observeHomeLayout: ObserveHomeLayoutUseCase,
) : ViewModel() {

    private val mutableState = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(observeSignedInUser(), observeThemeMode(), observeHomeLayout()) { user, mode, layout ->
                AppState(isSignedIn = user != null, themeMode = mode, homeLayout = layout)
            }.collect { mutableState.value = it }
        }
    }
}
