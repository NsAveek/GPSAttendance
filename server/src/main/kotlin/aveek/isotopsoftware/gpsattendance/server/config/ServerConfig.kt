package aveek.isotopsoftware.gpsattendance.server.config

import java.net.URI
import java.net.URLDecoder

/**
 * Settings, read from environment variables (Render's Environment page in production).
 * Keys and passwords never appear in [toString], so the start-up log can print it.
 */
class ServerConfig(
    val port: Int,
    val supabaseUrl: String,
    val supabasePublishableKey: String,
    val supabaseSecretKey: String,
    val database: DatabaseConfig,
) {
    override fun toString() = "ServerConfig(port=$port, supabaseUrl=$supabaseUrl, database=$database)"

    companion object {
        fun fromEnvironment(env: Map<String, String> = System.getenv()): ServerConfig {
            fun required(name: String): String =
                env[name]?.trim()?.takeIf { it.isNotEmpty() } ?: error("Missing environment variable $name")

            return ServerConfig(
                port = env["PORT"]?.toIntOrNull() ?: 8080,
                supabaseUrl = required("SUPABASE_URL").trimEnd('/'),
                supabasePublishableKey = required("SUPABASE_PUBLISHABLE_KEY"),
                supabaseSecretKey = required("SUPABASE_SECRET_KEY"),
                database = DatabaseConfig.fromPostgresUrl(
                    url = required("DATABASE_URL"),
                    maxPoolSize = env["DATABASE_POOL_SIZE"]?.toIntOrNull() ?: 3,
                ),
            )
        }
    }
}

class DatabaseConfig(
    val jdbcUrl: String,
    val user: String,
    val password: String,
    val maxPoolSize: Int,
) {
    override fun toString() = "DatabaseConfig(jdbcUrl=$jdbcUrl, user=$user, maxPoolSize=$maxPoolSize)"

    companion object {
        /**
         * Turns the connection string Supabase shows (postgresql://user:password@host:port/database)
         * into JDBC settings. Special characters in the password must be URL-encoded (@ as %40).
         */
        fun fromPostgresUrl(url: String, maxPoolSize: Int): DatabaseConfig {
            val uri = URI(url.trim())
            require(uri.scheme == "postgresql" || uri.scheme == "postgres") { "DATABASE_URL must start with postgresql://" }
            val userInfo = requireNotNull(uri.rawUserInfo) { "DATABASE_URL needs a user and a password" }
            val user = URLDecoder.decode(userInfo.substringBefore(':'), Charsets.UTF_8)
            val password = URLDecoder.decode(userInfo.substringAfter(':', ""), Charsets.UTF_8)
            require(user.isNotEmpty() && password.isNotEmpty()) { "DATABASE_URL needs a user and a password" }
            val host = requireNotNull(uri.host) { "DATABASE_URL needs a host" }
            val port = if (uri.port == -1) 5432 else uri.port
            val database = uri.path.orEmpty().removePrefix("/").ifEmpty { "postgres" }
            return DatabaseConfig(
                jdbcUrl = "jdbc:postgresql://$host:$port/$database?sslmode=require",
                user = user,
                password = password,
                maxPoolSize = maxPoolSize,
            )
        }
    }
}
