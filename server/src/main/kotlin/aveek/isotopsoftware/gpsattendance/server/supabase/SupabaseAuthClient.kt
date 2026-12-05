package aveek.isotopsoftware.gpsattendance.server.supabase

import aveek.isotopsoftware.gpsattendance.server.auth.EmailAlreadyRegisteredException
import aveek.isotopsoftware.gpsattendance.server.auth.IdentitySession
import aveek.isotopsoftware.gpsattendance.server.auth.IdentitySessions
import aveek.isotopsoftware.gpsattendance.server.auth.IdentityUnavailableException
import aveek.isotopsoftware.gpsattendance.server.auth.IdentityUser
import aveek.isotopsoftware.gpsattendance.server.auth.UserAdministration
import aveek.isotopsoftware.gpsattendance.server.auth.WeakPasswordException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Supabase Auth over its REST API. Account creation uses the secret key (admin rights, server only);
 * sign-in, refresh and token checks use the publishable key, as an app would.
 */
class SupabaseAuthClient(
    private val http: HttpClient,
    private val baseUrl: String,
    private val publishableKey: String,
    private val secretKey: String,
) : UserAdministration, IdentitySessions {

    override suspend fun createUser(email: String, password: String, fullName: String): IdentityUser {
        val response = send("create an account") {
            http.post("$baseUrl/auth/v1/admin/users") {
                withSecretKey()
                contentType(ContentType.Application.Json)
                // Invite codes are given out by the company, so the account starts confirmed
                setBody(CreateUserBody(email, password, emailConfirm = true, userMetadata = mapOf("full_name" to fullName)))
            }
        }
        if (response.status.isSuccess()) return response.body<UserBody>().toIdentityUser()
        val error = response.errorBody()
        when {
            error.isEmailTaken() -> throw EmailAlreadyRegisteredException()
            error.errorCode == "weak_password" -> throw WeakPasswordException(error.msg ?: "Choose a stronger password.")
        }
        throw unavailable("create an account", response)
    }

    override suspend fun deleteUser(userId: String) {
        val response = send("delete an account") {
            http.delete("$baseUrl/auth/v1/admin/users/$userId") { withSecretKey() }
        }
        if (!response.status.isSuccess() && response.status != HttpStatusCode.NotFound) {
            throw unavailable("delete an account", response)
        }
    }

    override suspend fun signIn(email: String, password: String): IdentitySession? {
        val response = send("sign in") {
            http.post("$baseUrl/auth/v1/token") {
                parameter("grant_type", "password")
                withPublishableKey()
                contentType(ContentType.Application.Json)
                setBody(PasswordGrantBody(email, password))
            }
        }
        return when {
            response.status.isSuccess() -> response.body<TokenBody>().toSession()
            // Wrong email or password
            response.status == HttpStatusCode.BadRequest || response.status == HttpStatusCode.Unauthorized -> null
            else -> throw unavailable("sign in", response)
        }
    }

    override suspend fun refresh(refreshToken: String): IdentitySession? {
        val response = send("refresh a session") {
            http.post("$baseUrl/auth/v1/token") {
                parameter("grant_type", "refresh_token")
                withPublishableKey()
                contentType(ContentType.Application.Json)
                setBody(RefreshGrantBody(refreshToken))
            }
        }
        return when {
            response.status.isSuccess() -> response.body<TokenBody>().toSession()
            // Expired, already used or unknown
            response.status == HttpStatusCode.BadRequest || response.status == HttpStatusCode.Unauthorized -> null
            else -> throw unavailable("refresh a session", response)
        }
    }

    override suspend fun signOut(accessToken: String) {
        // Ends this session only; an expired token is already signed out, so the result doesn't matter
        send("sign out") {
            http.post("$baseUrl/auth/v1/logout") {
                parameter("scope", "local")
                withPublishableKey()
                bearerAuth(accessToken)
            }
        }
    }

    override suspend fun userFor(accessToken: String): IdentityUser? {
        val response = send("check a session") {
            http.get("$baseUrl/auth/v1/user") {
                withPublishableKey()
                bearerAuth(accessToken)
            }
        }
        return when {
            response.status.isSuccess() -> response.body<UserBody>().toIdentityUser()
            response.status == HttpStatusCode.Unauthorized || response.status == HttpStatusCode.Forbidden -> null
            else -> throw unavailable("check a session", response)
        }
    }

    private fun HttpRequestBuilder.withSecretKey() {
        header("apikey", secretKey)
        bearerAuth(secretKey)
    }

    private fun HttpRequestBuilder.withPublishableKey() {
        header("apikey", publishableKey)
    }

    private suspend inline fun send(action: String, request: () -> HttpResponse): HttpResponse =
        try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw IdentityUnavailableException("Couldn't reach Supabase Auth to $action", e)
        }

    // The status only: error bodies can repeat what was sent
    private fun unavailable(action: String, response: HttpResponse) =
        IdentityUnavailableException("Supabase Auth couldn't $action (HTTP ${response.status.value})")

    private suspend fun HttpResponse.errorBody(): SupabaseError =
        runCatching { body<SupabaseError>() }.getOrElse { SupabaseError() }
}

@Serializable
private class CreateUserBody(
    val email: String,
    val password: String,
    @SerialName("email_confirm") val emailConfirm: Boolean,
    @SerialName("user_metadata") val userMetadata: Map<String, String>,
)

@Serializable
private class PasswordGrantBody(val email: String, val password: String)

@Serializable
private class RefreshGrantBody(@SerialName("refresh_token") val refreshToken: String)

@Serializable
private class TokenBody(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long,
    val user: UserBody,
) {
    fun toSession() = IdentitySession(accessToken, refreshToken, expiresIn, user.toIdentityUser())
}

@Serializable
private class UserBody(val id: String, val email: String? = null) {
    fun toIdentityUser() = IdentityUser(id = id, email = email.orEmpty())
}

@Serializable
private class SupabaseError(
    @SerialName("error_code") val errorCode: String? = null,
    val msg: String? = null,
) {
    fun isEmailTaken(): Boolean =
        errorCode == "email_exists" || errorCode == "user_already_exists" ||
            msg?.contains("already been registered", ignoreCase = true) == true
}
