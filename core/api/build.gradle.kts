import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
}

// The request and response types shared by the app and the server, and the input rules both check.
// The server's Docker build sets GPS_SERVER_ONLY=true and compiles only the JVM side (no Xcode there).
val serverOnly = System.getenv("GPS_SERVER_ONLY") == "true"

kotlin {
    applyDefaultHierarchyTemplate()

    // Android uses the JVM build of this module too
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    if (!serverOnly) {
        iosX64()
        iosArm64()
        iosSimulatorArm64()
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}
