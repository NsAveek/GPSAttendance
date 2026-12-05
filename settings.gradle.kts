pluginManagement {
    repositories {
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "GPS_Attendance"
// The server's Docker build sets GPS_SERVER_ONLY=true: it has no Android SDK or Xcode
if (System.getenv("GPS_SERVER_ONLY") == "true") {
    include(":core:api")
    include(":server")
} else {
    include(":androidApp")
    include(":shared")
    include(":core:common")
    include(":core:network")
    include(":core:location")
    include(":core:api")
    include(":feature:auth")
    include(":feature:attendance")
    include(":feature:profile")
    include(":server")
}
