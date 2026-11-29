package aveek.isotopsoftware.gpsattendance.core.session

/** The employee who is currently signed in. */
data class SignedInUser(
    val id: String,
    val username: String,
    val displayName: String,
    val email: String,
    val avatarUrl: String?,
) {
    /** Up to two initials for the avatar, e.g. "Emily Johnson" -> "EJ". */
    val initials: String
        get() = displayName.split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { username.take(1).uppercase() }
}
