package aveek.isotopsoftware.gpsattendance.auth.domain

import aveek.isotopsoftware.gpsattendance.core.result.AppError
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.data.model.AuthCredentials
import aveek.isotopsoftware.gpsattendance.domain.repository.AuthRepo

sealed interface SignInError : AppError {
    data object MissingCredentials : SignInError
    data object Rejected : SignInError
}

/** Signs the employee in and starts their session, which unlocks recording attendance. */
class SignInUseCase(
    private val repository: AuthRepo,
    private val sessionStore: SessionStore,
) {
    suspend operator fun invoke(username: String, password: String): AppResult<SignedInUser, SignInError> {
        if (username.isBlank() || password.isBlank()) {
            return AppResult.Failure(SignInError.MissingCredentials)
        }
        val account = repository.fetchUser(AuthCredentials(username.trim(), password))
            ?: return AppResult.Failure(SignInError.Rejected)

        val user = SignedInUser(
            id = account.id.toString(),
            username = account.username,
            displayName = "${account.firstName} ${account.lastName}".trim(),
            email = account.email,
            avatarUrl = account.image.ifBlank { null },
        )
        sessionStore.signIn(user)
        return AppResult.Success(user)
    }
}
