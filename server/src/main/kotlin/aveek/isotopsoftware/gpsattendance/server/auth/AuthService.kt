package aveek.isotopsoftware.gpsattendance.server.auth

import aveek.isotopsoftware.gpsattendance.core.api.ApiErrorCode
import aveek.isotopsoftware.gpsattendance.core.api.AuthSessionResponse
import aveek.isotopsoftware.gpsattendance.core.api.LoginRequest
import aveek.isotopsoftware.gpsattendance.core.api.MeResponse
import aveek.isotopsoftware.gpsattendance.core.api.MemberRoleDto
import aveek.isotopsoftware.gpsattendance.core.api.OrganizationDto
import aveek.isotopsoftware.gpsattendance.core.api.RefreshRequest
import aveek.isotopsoftware.gpsattendance.core.api.RegisterRequest
import aveek.isotopsoftware.gpsattendance.core.api.RegistrationProblem
import aveek.isotopsoftware.gpsattendance.core.api.RegistrationRules
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Registration with an invite code, sign-in, refresh, sign-out and "who am I".
 * Every session it hands out belongs to an active member of a company.
 */
class AuthService(
    private val users: UserAdministration,
    private val sessions: IdentitySessions,
    private val registrations: RegistrationStore,
    private val members: MemberDirectory,
) {

    suspend fun register(request: RegisterRequest): AuthSessionResponse {
        val problems = RegistrationRules.problemsWith(request)
        if (problems.isNotEmpty()) {
            throw AuthFailure(ApiErrorCode.INVALID_REQUEST, problems.joinToString(" ") { it.message })
        }
        val email = RegistrationRules.normalizeEmail(request.email)
        val fullName = request.fullName.trim()

        var created: IdentityUser? = null
        try {
            registrations.withUsableInvite(InviteCodes.hash(request.inviteCode), email) { invite, writer ->
                val user = createUser(email, request.password, fullName)
                created = user
                writer.addMember(user.id, fullName, invite)
            } ?: throw AuthFailure(ApiErrorCode.INVALID_INVITE, INVALID_INVITE_MESSAGE)
        } catch (e: Throwable) {
            // Don't leave an account behind that belongs to no company
            created?.let { user -> withContext(NonCancellable) { runCatching { users.deleteUser(user.id) } } }
            throw e
        }

        val session = sessions.signIn(email, request.password)
            ?: throw AuthFailure(ApiErrorCode.UNAVAILABLE, "Your account is ready, but signing in failed. Sign in again.")
        return sessionFor(session)
    }

    suspend fun login(request: LoginRequest): AuthSessionResponse {
        val email = RegistrationRules.normalizeEmail(request.email)
        if (!RegistrationRules.isPlausibleEmail(email) || request.password.isEmpty()) {
            throw AuthFailure(ApiErrorCode.INVALID_CREDENTIALS, WRONG_CREDENTIALS_MESSAGE)
        }
        val session = sessions.signIn(email, request.password)
            ?: throw AuthFailure(ApiErrorCode.INVALID_CREDENTIALS, WRONG_CREDENTIALS_MESSAGE)
        return sessionFor(session)
    }

    suspend fun refresh(request: RefreshRequest): AuthSessionResponse {
        val session = request.refreshToken.takeIf { it.isNotBlank() }?.let { sessions.refresh(it) }
            ?: throw AuthFailure(ApiErrorCode.SESSION_EXPIRED, SESSION_EXPIRED_MESSAGE)
        return sessionFor(session)
    }

    suspend fun logout(accessToken: String) {
        sessions.signOut(accessToken)
    }

    suspend fun me(accessToken: String): MeResponse {
        val user = sessions.userFor(accessToken)
            ?: throw AuthFailure(ApiErrorCode.SESSION_EXPIRED, SESSION_EXPIRED_MESSAGE)
        return meFor(user) ?: throw AuthFailure(ApiErrorCode.NO_MEMBERSHIP, NO_MEMBERSHIP_MESSAGE)
    }

    private suspend fun createUser(email: String, password: String, fullName: String): IdentityUser =
        try {
            users.createUser(email, password, fullName)
        } catch (e: EmailAlreadyRegisteredException) {
            throw AuthFailure(ApiErrorCode.EMAIL_TAKEN, "An account with this email already exists. Sign in instead.")
        } catch (e: WeakPasswordException) {
            throw AuthFailure(ApiErrorCode.INVALID_REQUEST, e.message ?: "Choose a stronger password.")
        }

    /** Only members get a session: anyone else is signed straight back out. */
    private suspend fun sessionFor(session: IdentitySession): AuthSessionResponse {
        val me = meFor(session.user)
        if (me == null) {
            runCatching { sessions.signOut(session.accessToken) }
            throw AuthFailure(ApiErrorCode.NO_MEMBERSHIP, NO_MEMBERSHIP_MESSAGE)
        }
        return AuthSessionResponse(
            accessToken = session.accessToken,
            refreshToken = session.refreshToken,
            expiresInSeconds = session.expiresInSeconds,
            me = me,
        )
    }

    private suspend fun meFor(user: IdentityUser): MeResponse? =
        members.activeMembership(user.id)?.let { membership ->
            MeResponse(
                userId = user.id,
                email = user.email,
                fullName = membership.fullName,
                organization = OrganizationDto(membership.organizationId, membership.organizationName),
                role = membership.role.toDto(),
            )
        }

    private companion object {
        const val INVALID_INVITE_MESSAGE = "This invite code isn't valid. Check it, or ask your administrator for a new one."
        const val WRONG_CREDENTIALS_MESSAGE = "Wrong email or password."
        const val SESSION_EXPIRED_MESSAGE = "Your session has ended. Sign in again."
        const val NO_MEMBERSHIP_MESSAGE = "Your account isn't part of a company. Ask your administrator for an invite."
    }
}

private fun MemberRole.toDto(): MemberRoleDto = when (this) {
    MemberRole.OWNER -> MemberRoleDto.OWNER
    MemberRole.ADMIN -> MemberRoleDto.ADMIN
    MemberRole.EMPLOYEE -> MemberRoleDto.EMPLOYEE
}

private val RegistrationProblem.message: String
    get() = when (this) {
        RegistrationProblem.INVITE_CODE_MISSING -> "Enter your invite code."
        RegistrationProblem.NAME_MISSING -> "Enter your name."
        RegistrationProblem.NAME_TOO_LONG -> "Your name can be at most ${RegistrationRules.MAX_NAME_LENGTH} characters."
        RegistrationProblem.EMAIL_INVALID -> "Enter a valid email address."
        RegistrationProblem.PASSWORD_TOO_SHORT -> "Use a password of at least ${RegistrationRules.MIN_PASSWORD_LENGTH} characters."
        RegistrationProblem.PASSWORD_TOO_LONG -> "Use a password of at most ${RegistrationRules.MAX_PASSWORD_LENGTH} characters."
    }
