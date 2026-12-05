package aveek.isotopsoftware.gpsattendance.server

import aveek.isotopsoftware.gpsattendance.core.api.ApiErrorCode
import aveek.isotopsoftware.gpsattendance.core.api.LoginRequest
import aveek.isotopsoftware.gpsattendance.core.api.MemberRoleDto
import aveek.isotopsoftware.gpsattendance.core.api.RefreshRequest
import aveek.isotopsoftware.gpsattendance.core.api.RegisterRequest
import aveek.isotopsoftware.gpsattendance.server.auth.AuthFailure
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AuthServiceTest {

    private val identity = FakeIdentity()
    private val members = FakeMembers()
    private val auth = authService(identity, members)

    private fun registration(
        code: String = "good-1234",
        email: String = " Emp@Example.com ",
        password: String = "long enough",
    ) = RegisterRequest(inviteCode = code, fullName = "  Emp Loyee ", email = email, password = password)

    @Test
    fun aValidInviteJoinsTheCompanyAndSignsIn() = runTest {
        val session = auth.register(registration())

        assertEquals("emp@example.com", session.me.email)
        assertEquals("Emp Loyee", session.me.fullName)
        assertEquals("org-1", session.me.organization.id)
        assertEquals(MemberRoleDto.EMPLOYEE, session.me.role)
        assertTrue(session.accessToken.isNotEmpty())
    }

    @Test
    fun anInvalidInviteCreatesNoAccount() = runTest {
        val failure = assertFailsWith<AuthFailure> { auth.register(registration(code = "WRONG")) }

        assertEquals(ApiErrorCode.INVALID_INVITE, failure.code)
        assertTrue(identity.accounts.isEmpty())
    }

    @Test
    fun ifSavingTheMemberFailsTheNewAccountIsRemoved() = runTest {
        members.failWhenSaving = true

        assertFailsWith<IllegalStateException> { auth.register(registration()) }

        assertTrue(identity.accounts.isEmpty())
        assertTrue(members.members.isEmpty())
    }

    @Test
    fun anEmailWithAnAccountAlreadyIsReported() = runTest {
        auth.register(registration())

        val failure = assertFailsWith<AuthFailure> { auth.register(registration()) }

        assertEquals(ApiErrorCode.EMAIL_TAKEN, failure.code)
    }

    @Test
    fun badInputIsRejectedBeforeAnythingIsCreated() = runTest {
        val failure = assertFailsWith<AuthFailure> { auth.register(registration(password = "short")) }

        assertEquals(ApiErrorCode.INVALID_REQUEST, failure.code)
        assertTrue(identity.accounts.isEmpty())
    }

    @Test
    fun aWrongPasswordIsInvalidCredentials() = runTest {
        auth.register(registration())

        val failure = assertFailsWith<AuthFailure> { auth.login(LoginRequest("emp@example.com", "not the password")) }

        assertEquals(ApiErrorCode.INVALID_CREDENTIALS, failure.code)
    }

    @Test
    fun signInIsCaseInsensitiveForTheEmail() = runTest {
        auth.register(registration())

        val session = auth.login(LoginRequest("EMP@example.com", "long enough"))

        assertEquals("emp@example.com", session.me.email)
    }

    @Test
    fun someoneWithoutACompanyIsSignedStraightBackOut() = runTest {
        identity.createUser("lone@example.com", "password1", "Lone")

        val failure = assertFailsWith<AuthFailure> { auth.login(LoginRequest("lone@example.com", "password1")) }

        assertEquals(ApiErrorCode.NO_MEMBERSHIP, failure.code)
        assertEquals(1, identity.signOuts)
    }

    @Test
    fun refreshAndMeReturnTheSameMember() = runTest {
        val first = auth.register(registration())

        val refreshed = auth.refresh(RefreshRequest(first.refreshToken))

        assertEquals(first.me, refreshed.me)
        assertEquals(first.me, auth.me(refreshed.accessToken))
    }

    @Test
    fun aUsedRefreshTokenMeansSignInAgain() = runTest {
        val first = auth.register(registration())
        auth.refresh(RefreshRequest(first.refreshToken))

        val failure = assertFailsWith<AuthFailure> { auth.refresh(RefreshRequest(first.refreshToken)) }

        assertEquals(ApiErrorCode.SESSION_EXPIRED, failure.code)
    }

    @Test
    fun anUnknownTokenMeansSignInAgain() = runTest {
        val failure = assertFailsWith<AuthFailure> { auth.me("not-a-token") }

        assertEquals(ApiErrorCode.SESSION_EXPIRED, failure.code)
    }
}
