package aveek.isotopsoftware.gpsattendance.core.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Joining a company with an invite code, and creating the account in the same step. */
@Serializable
data class RegisterRequest(
    val inviteCode: String,
    val fullName: String,
    val email: String,
    val password: String,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

@Serializable
data class RefreshRequest(
    val refreshToken: String,
)

/**
 * A signed-in session. The access token goes in `Authorization: Bearer …` on later calls and
 * expires after [expiresInSeconds]; the refresh token gets a new session without the password.
 */
@Serializable
data class AuthSessionResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresInSeconds: Long,
    val me: MeResponse,
)

/** Who is signed in, and the company they belong to. */
@Serializable
data class MeResponse(
    val userId: String,
    val email: String,
    val fullName: String,
    val organization: OrganizationDto,
    val role: MemberRoleDto,
)

@Serializable
data class OrganizationDto(
    val id: String,
    val name: String,
)

@Serializable
enum class MemberRoleDto {
    @SerialName("owner") OWNER,
    @SerialName("admin") ADMIN,
    @SerialName("employee") EMPLOYEE,
}

/** The body of every error response: a stable [code] for the app, and a message a person can read. */
@Serializable
data class ApiErrorResponse(
    val code: ApiErrorCode,
    val message: String,
)

@Serializable
enum class ApiErrorCode {
    /** The request was malformed or failed the input rules. */
    @SerialName("invalid_request") INVALID_REQUEST,

    /** The invite code doesn't exist, has expired, was used up or belongs to another email. */
    @SerialName("invalid_invite") INVALID_INVITE,

    @SerialName("email_taken") EMAIL_TAKEN,
    @SerialName("invalid_credentials") INVALID_CREDENTIALS,

    /** Signed in, but not an active member of any company. */
    @SerialName("no_membership") NO_MEMBERSHIP,

    /** The token is missing, expired or revoked: sign in again. */
    @SerialName("session_expired") SESSION_EXPIRED,

    @SerialName("rate_limited") RATE_LIMITED,
    @SerialName("unavailable") UNAVAILABLE,
}
