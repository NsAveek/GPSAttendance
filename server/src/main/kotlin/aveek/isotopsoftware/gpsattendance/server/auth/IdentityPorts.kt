package aveek.isotopsoftware.gpsattendance.server.auth

/** A person as the sign-in provider knows them. */
data class IdentityUser(val id: String, val email: String)

data class IdentitySession(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
    val user: IdentityUser,
)

/** Creating and removing accounts with the sign-in provider, which needs admin rights. */
interface UserAdministration {
    /**
     * Creates a confirmed account.
     * @throws EmailAlreadyRegisteredException if the email has an account already
     * @throws WeakPasswordException if the provider rejects the password
     * @throws IdentityUnavailableException if the provider can't be reached or fails
     */
    suspend fun createUser(email: String, password: String, fullName: String): IdentityUser

    /** Removes an account; does nothing if it's already gone. */
    suspend fun deleteUser(userId: String)
}

/** Signing in and out with the sign-in provider, and checking whose token a request carries. */
interface IdentitySessions {
    /** A new session, or null when the email or password is wrong. */
    suspend fun signIn(email: String, password: String): IdentitySession?

    /** A new session, or null when the refresh token is expired, already used or unknown. */
    suspend fun refresh(refreshToken: String): IdentitySession?

    /** Ends the session; safe to call with an expired token. */
    suspend fun signOut(accessToken: String)

    /** The person the access token belongs to, or null when it's invalid or expired. */
    suspend fun userFor(accessToken: String): IdentityUser?
}

class EmailAlreadyRegisteredException : Exception("Email already registered")

class WeakPasswordException(message: String) : Exception(message)

/** The sign-in provider couldn't be reached or answered with an unexpected error. */
class IdentityUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)
