package aveek.isotopsoftware.gpsattendance.core.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for who is signed in. Both apps switch between the sign-in screens
 * and the signed-in screens from this, and only a signed-in user can record attendance.
 */
interface SessionStore {
    val currentUser: StateFlow<SignedInUser?>
    fun signIn(user: SignedInUser)
    fun signOut()
}

/**
 * Keeps the session in memory, so a restart signs the user out. Persisting the session
 * (with the token in secure storage) comes with the real backend.
 */
class InMemorySessionStore : SessionStore {
    private val user = MutableStateFlow<SignedInUser?>(null)
    override val currentUser: StateFlow<SignedInUser?> = user.asStateFlow()

    override fun signIn(user: SignedInUser) {
        this.user.value = user
    }

    override fun signOut() {
        user.value = null
    }
}
