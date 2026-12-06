package aveek.isotopsoftware.gpsattendance.server.config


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
        private val SCHEMES = listOf("postgresql://", "postgres://")

        /**
         * Turns the connection string Supabase shows (postgresql://user:password@host:port/database)
         * into JDBC settings. The password may be typed as it is, special characters included, or
         * URL-encoded (@ as %40). Messages never repeat the string, since it holds the password.
         */
        fun fromPostgresUrl(url: String, maxPoolSize: Int): DatabaseConfig {
            val value = url.trim().removeSurrounding("'").removeSurrounding("\"")
            val scheme = SCHEMES.firstOrNull { value.startsWith(it) }
            require(scheme != null) { "DATABASE_URL must start with postgresql://" }
            val rest = value.removePrefix(scheme)

            // The host never contains "@", but a password can: split at the last one
            val at = rest.lastIndexOf('@')
            require(at > 0) { "DATABASE_URL needs user:password@host after postgresql://" }
            val userInfo = rest.substring(0, at)
            val colon = userInfo.indexOf(':')
            require(colon > 0 && colon < userInfo.length - 1) { "DATABASE_URL needs a user and a password, as user:password@host" }
            val user = percentDecode(userInfo.substring(0, colon))
            val password = percentDecode(userInfo.substring(colon + 1))
            require(!(password.startsWith("[") && password.endsWith("]"))) {
                "DATABASE_URL still has square brackets around the password: replace [YOUR-PASSWORD], brackets included, with the password itself"
            }

            val address = rest.substring(at + 1).substringBefore('?')
            val hostAndPort = address.substringBefore('/')
            val host = hostAndPort.substringBefore(':')
            require(host.isNotEmpty()) { "DATABASE_URL needs a host after the @" }
            val port = hostAndPort.substringAfter(':', "").ifEmpty { "5432" }.toIntOrNull()
            require(port != null) { "DATABASE_URL has a port that isn't a number" }
            val database = address.substringAfter('/', "").ifEmpty { "postgres" }

            return DatabaseConfig(
                jdbcUrl = "jdbc:postgresql://$host:$port/$database?sslmode=require",
                user = user,
                password = password,
                maxPoolSize = maxPoolSize,
            )
        }

        /** Decodes %XX sequences only, so a "+" or a lone "%" in a typed password stays as it is. */
        private fun percentDecode(text: String): String {
            if ('%' !in text) return text
            val bytes = java.io.ByteArrayOutputStream()
            var i = 0
            while (i < text.length) {
                val hex = if (text[i] == '%' && i + 2 < text.length) text.substring(i + 1, i + 3) else null
                val decoded = hex?.takeIf { pair -> pair.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' } }?.toInt(16)
                if (decoded != null) {
                    bytes.write(decoded)
                    i += 3
                } else {
                    bytes.write(text[i].toString().toByteArray(Charsets.UTF_8))
                    i += 1
                }
            }
            return bytes.toString(Charsets.UTF_8)
        }
    }
}
