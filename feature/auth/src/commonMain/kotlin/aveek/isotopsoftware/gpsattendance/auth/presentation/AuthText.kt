package aveek.isotopsoftware.gpsattendance.auth.presentation

import aveek.isotopsoftware.gpsattendance.core.text.TextKey

/** Every user-facing string of the auth feature. The words are in strings.xml / Localizable.strings. */
enum class AuthText(override val resourceKey: String) : TextKey {
    LOGIN_MISSING_CREDENTIALS("auth_login_missing_credentials"),
    LOGIN_REJECTED("auth_login_rejected"),
    LOGIN_FORGOT_PASSWORD_UNAVAILABLE("auth_login_forgot_password_unavailable"),
}
