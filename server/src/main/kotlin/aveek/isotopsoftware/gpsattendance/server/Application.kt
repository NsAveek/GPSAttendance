package aveek.isotopsoftware.gpsattendance.server

import aveek.isotopsoftware.gpsattendance.server.auth.AuthService
import aveek.isotopsoftware.gpsattendance.server.auth.authRoutes
import aveek.isotopsoftware.gpsattendance.server.config.ServerConfig
import aveek.isotopsoftware.gpsattendance.server.http.healthRoutes
import aveek.isotopsoftware.gpsattendance.server.http.installHttpPlugins
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.log
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.routing.routing

fun main() {
    val config = ServerConfig.fromEnvironment()
    val dependencies = ServerDependencies.create(config)
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        log.info("Starting with $config")
        module(dependencies.authService)
        monitor.subscribe(ApplicationStopped) { dependencies.close() }
    }.start(wait = true)
}

/** The HTTP API. Kept apart from [main] so tests can run it with fake dependencies. */
fun Application.module(authService: AuthService) {
    installHttpPlugins()
    routing {
        healthRoutes()
        authRoutes(authService)
    }
}
