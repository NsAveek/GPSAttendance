package aveek.isotopsoftware.gpsattendance.server.db

import aveek.isotopsoftware.gpsattendance.server.config.DatabaseConfig
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.Connection
import javax.sql.DataSource

object Database {
    /** A small pool: Supabase's free plan allows only a few connections. */
    fun dataSource(config: DatabaseConfig): HikariDataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = config.jdbcUrl
            username = config.user
            password = config.password
            maximumPoolSize = config.maxPoolSize
            minimumIdle = 0
            connectionTimeout = 10_000
            idleTimeout = 120_000
            maxLifetime = 600_000
            // Start even if the database is paused (free plan); requests fail until it's back
            initializationFailTimeout = -1
            poolName = "gps-attendance"
        },
    )
}

/** Runs [block] in one transaction on a pooled connection: committed if it returns, rolled back if it throws. */
internal suspend fun <T> DataSource.inTransaction(block: suspend (Connection) -> T): T =
    withContext(Dispatchers.IO) {
        connection.use { connection ->
            connection.autoCommit = false
            try {
                block(connection).also { connection.commit() }
            } catch (e: Throwable) {
                runCatching { connection.rollback() }
                throw e
            }
        }
    }

/** Runs [block] on a pooled connection, outside a transaction. */
internal suspend fun <T> DataSource.withConnection(block: (Connection) -> T): T =
    withContext(Dispatchers.IO) { connection.use(block) }
