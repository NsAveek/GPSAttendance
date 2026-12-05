package aveek.isotopsoftware.gpsattendance.server

import aveek.isotopsoftware.gpsattendance.core.api.ApiRoutes
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoutesTest {

    @Test
    fun healthAnswersWithoutTheDatabase() = testApplication {
        application { module(authService()) }

        val response = client.get(ApiRoutes.HEALTH)

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue("\"ok\"" in response.bodyAsText())
    }

    @Test
    fun registeringReturnsCreatedWithASession() = testApplication {
        application { module(authService()) }

        val response = client.post(ApiRoutes.REGISTER) {
            contentType(ContentType.Application.Json)
            setBody("""{"inviteCode":"$GOOD_CODE","fullName":"Emily","email":"emily@example.com","password":"long enough"}""")
        }

        assertEquals(HttpStatusCode.Created, response.status)
        assertTrue("accessToken" in response.bodyAsText())
    }

    @Test
    fun unreadableJsonIsAClearError() = testApplication {
        application { module(authService()) }

        val response = client.post(ApiRoutes.LOGIN) {
            contentType(ContentType.Application.Json)
            setBody("{not json")
        }

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue("invalid_request" in response.bodyAsText())
    }

    @Test
    fun wrongPasswordIsUnauthorized() = testApplication {
        application { module(authService()) }

        val response = client.post(ApiRoutes.LOGIN) {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"nobody@example.com","password":"whatever1"}""")
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertTrue("invalid_credentials" in response.bodyAsText())
    }

    @Test
    fun meWithoutATokenAsksToSignIn() = testApplication {
        application { module(authService()) }

        val response = client.get(ApiRoutes.ME)

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertTrue("session_expired" in response.bodyAsText())
    }
}
