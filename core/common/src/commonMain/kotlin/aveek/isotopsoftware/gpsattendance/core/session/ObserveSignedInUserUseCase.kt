package aveek.isotopsoftware.gpsattendance.core.session

import kotlinx.coroutines.flow.StateFlow

/** Emits the signed-in user, or null when nobody is signed in. */
class ObserveSignedInUserUseCase(private val sessionStore: SessionStore) {
    operator fun invoke(): StateFlow<SignedInUser?> = sessionStore.currentUser
}
