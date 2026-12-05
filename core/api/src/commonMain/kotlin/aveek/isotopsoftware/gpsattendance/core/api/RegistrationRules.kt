package aveek.isotopsoftware.gpsattendance.core.api

/** Input rules the app and the server both check, so the app can explain a problem before sending. */
object RegistrationRules {
    const val MIN_PASSWORD_LENGTH = 8

    // Passwords are hashed with bcrypt, which only uses the first 72 bytes
    const val MAX_PASSWORD_LENGTH = 72
    const val MAX_NAME_LENGTH = 120
    const val MAX_EMAIL_LENGTH = 254

    /** An invite code as it's stored: letters and digits only, in uppercase (" ab-12 cd" → "AB12CD"). */
    fun normalizeInviteCode(raw: String): String =
        raw.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }.uppercase()

    fun normalizeEmail(raw: String): String = raw.trim().lowercase()

    /** A light check (one "@", text on both sides, a dot in the domain); the email provider does the rest. */
    fun isPlausibleEmail(email: String): Boolean {
        val at = email.indexOf('@')
        if (email.length > MAX_EMAIL_LENGTH || at <= 0 || at != email.lastIndexOf('@')) return false
        if (email.any { it.isWhitespace() }) return false
        val domain = email.substring(at + 1)
        return domain.length >= 3 && '.' in domain && !domain.startsWith('.') && !domain.endsWith('.')
    }

    /** Everything wrong with [request], or an empty list when it can be sent. */
    fun problemsWith(request: RegisterRequest): List<RegistrationProblem> = buildList {
        if (normalizeInviteCode(request.inviteCode).isEmpty()) add(RegistrationProblem.INVITE_CODE_MISSING)
        val name = request.fullName.trim()
        if (name.isEmpty()) add(RegistrationProblem.NAME_MISSING)
        if (name.length > MAX_NAME_LENGTH) add(RegistrationProblem.NAME_TOO_LONG)
        if (!isPlausibleEmail(normalizeEmail(request.email))) add(RegistrationProblem.EMAIL_INVALID)
        if (request.password.length < MIN_PASSWORD_LENGTH) add(RegistrationProblem.PASSWORD_TOO_SHORT)
        if (request.password.length > MAX_PASSWORD_LENGTH) add(RegistrationProblem.PASSWORD_TOO_LONG)
    }
}

enum class RegistrationProblem {
    INVITE_CODE_MISSING,
    NAME_MISSING,
    NAME_TOO_LONG,
    EMAIL_INVALID,
    PASSWORD_TOO_SHORT,
    PASSWORD_TOO_LONG,
}
