package aveek.isotopsoftware.gpsattendance.server

import aveek.isotopsoftware.gpsattendance.server.auth.InviteCodes
import aveek.isotopsoftware.gpsattendance.server.config.DatabaseConfig
import aveek.isotopsoftware.gpsattendance.server.config.ServerConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InviteCodesAndConfigTest {

    @Test
    fun codesAreHashedTheWayTheDatabaseSeedStoresThem() {
        // encode(digest('ABC', 'sha256'), 'hex') in Postgres
        assertEquals("b5d4045c3f466fa91fe2cc6abe79232a1a57cdf104f7a26e716e0a1e2789df78", InviteCodes.hash("ABC"))
    }

    @Test
    fun spacesDashesAndCaseDontChangeTheHash() {
        assertEquals(InviteCodes.hash("ABC"), InviteCodes.hash(" a-b c "))
    }

    @Test
    fun supabaseConnectionStringBecomesJdbcSettings() {
        val database = DatabaseConfig.fromPostgresUrl(
            "postgresql://postgres.abcd:s3cr%40t@aws-0-ap-southeast-1.pooler.supabase.com:5432/postgres",
            maxPoolSize = 3,
        )

        assertEquals("jdbc:postgresql://aws-0-ap-southeast-1.pooler.supabase.com:5432/postgres?sslmode=require", database.jdbcUrl)
        assertEquals("postgres.abcd", database.user)
        assertEquals("s3cr@t", database.password)
    }

    @Test
    fun aPasswordCanBePastedAsItIsWithSpecialCharacters() {
        val database = DatabaseConfig.fromPostgresUrl(
            "'postgresql://postgres.abcd:p@ss/w#rd?+1%@aws-1-ap-southeast-1.pooler.supabase.com:5432/postgres'",
            maxPoolSize = 3,
        )

        assertEquals("jdbc:postgresql://aws-1-ap-southeast-1.pooler.supabase.com:5432/postgres?sslmode=require", database.jdbcUrl)
        assertEquals("postgres.abcd", database.user)
        assertEquals("p@ss/w#rd?+1%", database.password)
    }

    @Test
    fun aPasswordStillInSquareBracketsIsExplained() {
        val failure = assertFailsWith<IllegalArgumentException> {
            DatabaseConfig.fromPostgresUrl("postgresql://postgres.abcd:[hunter2pass]@db.example.com:5432/postgres", maxPoolSize = 3)
        }

        assertTrue("brackets" in failure.message.orEmpty())
        assertFalse("hunter2pass" in failure.message.orEmpty())
    }

    @Test
    fun keysAndPasswordsStayOutOfTheLog() {
        val config = ServerConfig.fromEnvironment(
            mapOf(
                "SUPABASE_URL" to "https://example.supabase.co/",
                "SUPABASE_PUBLISHABLE_KEY" to "sb_publishable_visible",
                "SUPABASE_SECRET_KEY" to "sb_secret_hidden",
                "DATABASE_URL" to "postgresql://postgres.abcd:hunter2pass@db.example.com:5432/postgres",
            ),
        )

        val text = config.toString()
        assertFalse("sb_secret_hidden" in text)
        assertFalse("hunter2pass" in text)
        assertFalse("sb_publishable_visible" in text)
        assertEquals("https://example.supabase.co", config.supabaseUrl)
        assertEquals(8080, config.port)
    }

    @Test
    fun aMissingSettingIsNamed() {
        val failure = assertFailsWith<IllegalStateException> { ServerConfig.fromEnvironment(emptyMap()) }

        assertTrue("SUPABASE_URL" in failure.message.orEmpty())
    }
}
