package aveek.isotopsoftware.gpsattendance.android.presentation.components.home

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import aveek.isotopsoftware.gpsattendance.attendance.presentation.IdentityFailure
import aveek.isotopsoftware.gpsattendance.android.R

// Fingerprint or face, with the screen-lock PIN/pattern as fallback. This pair is the one
// combination BiometricPrompt supports on every API level from 24.
private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

/**
 * Shows the system fingerprint bottom sheet. [onResult] gets null on success, or why it failed.
 */
fun FragmentActivity.verifyIdentity(onResult: (IdentityFailure?) -> Unit) {
    if (BiometricManager.from(this).canAuthenticate(AUTHENTICATORS) != BiometricManager.BIOMETRIC_SUCCESS) {
        onResult(IdentityFailure.UNAVAILABLE)
        return
    }
    val prompt = BiometricPrompt(
        this,
        ContextCompat.getMainExecutor(this),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(null)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON
                onResult(if (cancelled) IdentityFailure.CANCELLED else IdentityFailure.FAILED)
            }
            // onAuthenticationFailed (one unrecognised finger) keeps the sheet open: nothing to do
        },
    )
    prompt.authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.identity_title))
            .setSubtitle(getString(R.string.identity_subtitle))
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
    )
}

/** The Activity behind a Compose context (it may be wrapped). */
tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
