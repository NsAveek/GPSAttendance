package aveek.isotopsoftware.gpsattendance.profile.domain

import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import kotlinx.coroutines.flow.StateFlow

class ObserveThemeModeUseCase(private val repository: ThemeRepository) {
    operator fun invoke(): StateFlow<ThemeMode> = repository.themeMode
}

class SetThemeModeUseCase(private val repository: ThemeRepository) {
    operator fun invoke(mode: ThemeMode) = repository.setThemeMode(mode)
}

/** Ends the session; both apps then return to the sign-in screen. */
class SignOutUseCase(private val sessionStore: SessionStore) {
    operator fun invoke() = sessionStore.signOut()
}
