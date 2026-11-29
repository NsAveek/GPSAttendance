package aveek.isotopsoftware.gpsattendance.auth

import aveek.isotopsoftware.gpsattendance.auth.domain.SignInError
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginIntent
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginState
import aveek.isotopsoftware.gpsattendance.auth.presentation.reduceLogin
import aveek.isotopsoftware.gpsattendance.auth.presentation.reduceSignInResult
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class LoginReducerTest {

    @Test
    fun typingClearsThePreviousError() {
        val state = LoginState(errorMessage = "Sign-in failed")
        val next = reduceLogin(state, LoginIntent.UsernameChanged("new"))
        assertEquals("new", next.username)
        assertNull(next.errorMessage)
    }

    @Test
    fun rejectedSignInShowsAnErrorAndStopsLoading() {
        val next = reduceSignInResult(LoginState(isLoading = true), AppResult.Failure(SignInError.Rejected))
        assertFalse(next.isLoading)
        assertEquals("Sign-in failed. Check your username and password.", next.errorMessage)
    }

    @Test
    fun successfulSignInClearsThePassword() {
        val user = SignedInUser("1", "emilys", "Emily Johnson", "e@example.com", null)
        val next = reduceSignInResult(LoginState(isLoading = true), AppResult.Success(user))
        assertFalse(next.isLoading)
        assertEquals("", next.password)
    }
}
