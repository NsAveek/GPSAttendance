package aveek.isotopsoftware.gpsattendance.server

import aveek.isotopsoftware.gpsattendance.server.auth.AuthService
import aveek.isotopsoftware.gpsattendance.server.auth.EmailAlreadyRegisteredException
import aveek.isotopsoftware.gpsattendance.server.auth.IdentitySession
import aveek.isotopsoftware.gpsattendance.server.auth.IdentitySessions
import aveek.isotopsoftware.gpsattendance.server.auth.IdentityUser
import aveek.isotopsoftware.gpsattendance.server.auth.Invite
import aveek.isotopsoftware.gpsattendance.server.auth.InviteCodes
import aveek.isotopsoftware.gpsattendance.server.auth.MemberDirectory
import aveek.isotopsoftware.gpsattendance.server.auth.MemberRole
import aveek.isotopsoftware.gpsattendance.server.auth.Membership
import aveek.isotopsoftware.gpsattendance.server.auth.NewMemberWriter
import aveek.isotopsoftware.gpsattendance.server.auth.RegistrationStore
import aveek.isotopsoftware.gpsattendance.server.auth.UserAdministration

internal const val GOOD_CODE = "GOOD1234"

internal class FakeAccount(val email: String, val password: String)

/** Supabase Auth in memory: accounts, and access and refresh tokens that work once each. */
internal class FakeIdentity : UserAdministration, IdentitySessions {
    val accounts = linkedMapOf<String, FakeAccount>()
    var signOuts = 0
    private val accessTokens = mutableMapOf<String, String>()
    private val refreshTokens = mutableMapOf<String, String>()
    private var next = 0

    override suspend fun createUser(email: String, password: String, fullName: String): IdentityUser {
        if (accounts.values.any { it.email == email }) throw EmailAlreadyRegisteredException()
        val id = "user-${++next}"
        accounts[id] = FakeAccount(email, password)
        return IdentityUser(id, email)
    }

    override suspend fun deleteUser(userId: String) {
        accounts.remove(userId)
    }

    override suspend fun signIn(email: String, password: String): IdentitySession? {
        val id = accounts.entries.firstOrNull { it.value.email == email && it.value.password == password }?.key
            ?: return null
        return newSession(id)
    }

    override suspend fun refresh(refreshToken: String): IdentitySession? =
        refreshTokens.remove(refreshToken)?.let { newSession(it) }

    override suspend fun signOut(accessToken: String) {
        signOuts++
        accessTokens.remove(accessToken)
    }

    override suspend fun userFor(accessToken: String): IdentityUser? =
        accessTokens[accessToken]?.let { IdentityUser(it, accounts.getValue(it).email) }

    private fun newSession(userId: String): IdentitySession {
        val n = ++next
        accessTokens["access-$n"] = userId
        refreshTokens["refresh-$n"] = userId
        return IdentitySession("access-$n", "refresh-$n", 3600, IdentityUser(userId, accounts.getValue(userId).email))
    }
}

/** The database in memory: one usable invite, and members saved only when the whole join succeeds. */
internal class FakeMembers(
    private val usableCodeHash: String = InviteCodes.hash(GOOD_CODE),
    private val invite: Invite = Invite("invite-1", "org-1", MemberRole.EMPLOYEE),
) : RegistrationStore, MemberDirectory {
    val members = mutableMapOf<String, Membership>()
    var failWhenSaving = false

    override suspend fun <T> withUsableInvite(
        codeHash: String,
        email: String,
        join: suspend (Invite, NewMemberWriter) -> T,
    ): T? {
        if (codeHash != usableCodeHash) return null
        val pending = mutableMapOf<String, Membership>()
        val writer = NewMemberWriter { userId, fullName, used ->
            check(!failWhenSaving) { "Database unavailable" }
            pending[userId] = Membership(userId, fullName, used.organizationId, "Isotop Software", used.role)
        }
        return join(invite, writer).also { members += pending }
    }

    override suspend fun activeMembership(userId: String): Membership? = members[userId]
}

internal fun authService(identity: FakeIdentity = FakeIdentity(), members: FakeMembers = FakeMembers()) =
    AuthService(users = identity, sessions = identity, registrations = members, members = members)
