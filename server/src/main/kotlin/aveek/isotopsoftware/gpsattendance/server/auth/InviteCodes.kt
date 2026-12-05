package aveek.isotopsoftware.gpsattendance.server.auth

import aveek.isotopsoftware.gpsattendance.core.api.RegistrationRules
import java.security.MessageDigest

/** Invite codes are stored only as hashes, so a database leak doesn't hand out usable codes. */
object InviteCodes {
    /** SHA-256, as lowercase hex, of the normalized code: the same value the database stores. */
    fun hash(rawCode: String): String {
        val normalized = RegistrationRules.normalizeInviteCode(rawCode)
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { "%02x".format(it) }
    }
}
