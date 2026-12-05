package aveek.isotopsoftware.gpsattendance.core.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegistrationRulesTest {

    @Test
    fun inviteCodesKeepOnlyLettersAndDigitsInUppercase() {
        assertEquals("AB12CD", RegistrationRules.normalizeInviteCode(" ab-12 cd "))
    }

    @Test
    fun emailsAreTrimmedAndLowercased() {
        assertEquals("emily@example.com", RegistrationRules.normalizeEmail("  Emily@Example.COM "))
    }

    @Test
    fun plausibleEmails() {
        assertTrue(RegistrationRules.isPlausibleEmail("a@b.co"))
        assertFalse(RegistrationRules.isPlausibleEmail("a@b"))
        assertFalse(RegistrationRules.isPlausibleEmail("@b.co"))
        assertFalse(RegistrationRules.isPlausibleEmail("a@@b.co"))
        assertFalse(RegistrationRules.isPlausibleEmail("a b@c.co"))
        assertFalse(RegistrationRules.isPlausibleEmail("a@.co"))
    }

    @Test
    fun everyProblemIsReported() {
        val problems = RegistrationRules.problemsWith(RegisterRequest(inviteCode = " - ", fullName = " ", email = "x", password = "short"))
        assertEquals(
            listOf(
                RegistrationProblem.INVITE_CODE_MISSING,
                RegistrationProblem.NAME_MISSING,
                RegistrationProblem.EMAIL_INVALID,
                RegistrationProblem.PASSWORD_TOO_SHORT,
            ),
            problems,
        )
    }

    @Test
    fun aCompleteRequestHasNoProblems() {
        val request = RegisterRequest("AB12CD34", "Emily Johnson", "emily@example.com", "long enough")
        assertTrue(RegistrationRules.problemsWith(request).isEmpty())
    }
}
