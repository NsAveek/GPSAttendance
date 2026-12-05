package aveek.isotopsoftware.gpsattendance.server.auth

enum class MemberRole {
    OWNER,
    ADMIN,
    EMPLOYEE,
}

/** An invite code that can still be used, and what it grants. */
data class Invite(
    val id: String,
    val organizationId: String,
    val role: MemberRole,
)

/** A person's active place in a company. */
data class Membership(
    val userId: String,
    val fullName: String,
    val organizationId: String,
    val organizationName: String,
    val role: MemberRole,
)

/** Redeeming invite codes. */
interface RegistrationStore {
    /**
     * Finds the invite whose code hashes to [codeHash] and that [email] can still use: not revoked or
     * expired, with uses left, and either open to anyone or locked to that email. Keeps it locked while
     * [join] runs, in one transaction, so two people can't take the last use at once. If [join] throws,
     * nothing is saved.
     *
     * @return what [join] returned, or null (without running [join]) when there's no usable invite
     */
    suspend fun <T> withUsableInvite(
        codeHash: String,
        email: String,
        join: suspend (Invite, NewMemberWriter) -> T,
    ): T?
}

/** Saves a new member inside [RegistrationStore.withUsableInvite]'s transaction, using up one invite. */
fun interface NewMemberWriter {
    fun addMember(userId: String, fullName: String, invite: Invite)
}

/** Looking up who belongs where. */
interface MemberDirectory {
    /** The person's active membership, or null if they belong to no company or were disabled. */
    suspend fun activeMembership(userId: String): Membership?
}
