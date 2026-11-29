package aveek.isotopsoftware.gpsattendance.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.auth.domain.SignInError
import aveek.isotopsoftware.gpsattendance.auth.domain.SignInUseCase
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// dummyjson demo account, prefilled for testing until the real backend exists
private const val DEMO_USERNAME = "emilys"
private const val DEMO_PASSWORD = "emilyspass"

data class LoginState(
    val username: String = DEMO_USERNAME,
    val password: String = DEMO_PASSWORD,
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
) {
    val canSubmit: Boolean get() = !isLoading && username.isNotBlank() && password.isNotBlank()
}

sealed interface LoginIntent {
    data class UsernameChanged(val value: String) : LoginIntent
    data class PasswordChanged(val value: String) : LoginIntent
    data object Submit : LoginIntent
    data object ForgotPassword : LoginIntent
}

sealed interface LoginEffect {
    data class ShowMessage(val message: UiText) : LoginEffect
}

/**
 * Sign-in screen (MVI). A successful sign-in starts the session, and the apps switch to the
 * signed-in screens from the session, so there is no navigation effect here.
 */
class LoginViewModel(private val signIn: SignInUseCase) : ViewModel() {

    private val mutableState = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = mutableState.asStateFlow()

    private val effectChannel = Channel<LoginEffect>(Channel.BUFFERED)
    val effects: Flow<LoginEffect> = effectChannel.receiveAsFlow()

    fun onIntent(intent: LoginIntent) {
        when (intent) {
            is LoginIntent.UsernameChanged, is LoginIntent.PasswordChanged ->
                mutableState.update { reduceLogin(it, intent) }

            LoginIntent.Submit -> submit()

            LoginIntent.ForgotPassword -> effectChannel.trySend(
                LoginEffect.ShowMessage(UiText(AuthText.LOGIN_FORGOT_PASSWORD_UNAVAILABLE))
            )
        }
    }

    private fun submit() {
        val current = mutableState.value
        if (!current.canSubmit) return
        mutableState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = signIn(current.username, current.password)
            mutableState.update { reduceSignInResult(it, result) }
        }
    }
}

internal fun reduceLogin(state: LoginState, intent: LoginIntent): LoginState = when (intent) {
    is LoginIntent.UsernameChanged -> state.copy(username = intent.value, errorMessage = null)
    is LoginIntent.PasswordChanged -> state.copy(password = intent.value, errorMessage = null)
    LoginIntent.Submit, LoginIntent.ForgotPassword -> state
}

internal fun reduceSignInResult(
    state: LoginState,
    result: AppResult<SignedInUser, SignInError>,
): LoginState = when (result) {
    is AppResult.Success -> state.copy(isLoading = false, password = "")
    is AppResult.Failure -> state.copy(
        isLoading = false,
        errorMessage = when (result.error) {
            SignInError.MissingCredentials -> UiText(AuthText.LOGIN_MISSING_CREDENTIALS)
            SignInError.Rejected -> UiText(AuthText.LOGIN_REJECTED)
        },
    )
}
