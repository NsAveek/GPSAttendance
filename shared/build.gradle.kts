import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
}

kotlin {
    applyDefaultHierarchyTemplate()

    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach {
        it.binaries.framework {
            baseName = "shared"
            // Swift sees the feature and common types directly from the umbrella framework
            export(project(":core:common"))
            export(project(":feature:auth"))
            export(project(":feature:attendance"))
            export(project(":feature:profile"))
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Umbrella module: aggregates the features for Android and the iOS framework
            api(project(":core:common"))
            api(project(":feature:auth"))
            api(project(":feature:attendance"))
            api(project(":feature:profile"))
            implementation(project(":core:network"))
            implementation(project(":core:location"))
            api(libs.koin.core)
        }
        androidMain.dependencies {
            // androidContext() for the platform module
            implementation(libs.koin.android)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.koin.test)
        }
    }
}

android {
    namespace = "aveek.isotopsoftware.gpsattendance"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
