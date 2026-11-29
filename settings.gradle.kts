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
include(":androidApp")
include(":shared")
include(":core:common")
include(":core:network")
include(":core:location")
include(":feature:auth")
include(":feature:attendance")
include(":feature:profile")