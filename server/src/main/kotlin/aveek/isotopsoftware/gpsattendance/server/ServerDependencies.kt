package aveek.isotopsoftware.gpsattendance.server

import aveek.isotopsoftware.gpsattendance.server.auth.AuthService
import aveek.isotopsoftware.gpsattendance.server.config.ServerConfig
import aveek.isotopsoftware.gpsattendance.server.db.Database
import aveek.isotopsoftware.gpsattendance.server.db.JdbcMemberDirectory
import aveek.isotopsoftware.gpsattendance.server.db.JdbcRegistrationStore
import aveek.isotopsoftware.gpsattendance.server.supabase.SupabaseAuthClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** Builds the real dependencies once at start-up, and closes them when the server stops. */
class ServerDependencies private constructor(
    val authService: AuthService,
    private val resources: List<AutoCloseable>,
) : AutoCloseable {

    override fun close() {
        resources.asReversed().forEach { runCatching { it.close() } }
    }

    companion object {
        fun create(config: ServerConfig): ServerDependencies {
            val http = HttpClient(CIO) {
                // Supabase's error statuses are read and mapped, not thrown
                expectSuccess = false
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true; explicitNulls = false })
                }
                install(HttpTimeout) {
                    connectTimeoutMillis = 10_000
                    requestTimeoutMillis = 15_000
                }
            }
            val supabase = SupabaseAuthClient(
                http = http,
                baseUrl = config.supabaseUrl,
                publishableKey = config.supabasePublishableKey,
                secretKey = config.supabaseSecretKey,
            )
            val dataSource = Database.dataSource(config.database)
            val authService = AuthService(
                users = supabase,
                sessions = supabase,
                registrations = JdbcRegistrationStore(dataSource),
                members = JdbcMemberDirectory(dataSource),
            )
            return ServerDependencies(authService, listOf(http, dataSource))
        }
    }
}
