import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "local.drowse.toolchainsmoke"
    compileSdk {
        version = release(libs.versions.android.compile.sdk.major.get().toInt()) {
            minorApiLevel = libs.versions.android.compile.sdk.minor.get().toInt()
        }
    }
    buildToolsVersion = libs.versions.android.build.tools.get()

    defaultConfig {
        applicationId = "local.drowse.toolchainsmoke"
        minSdk = 24
        targetSdk = libs.versions.android.compile.sdk.major.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation(platform(libs.androidx.compose.bom))
    implementation("androidx.compose.foundation:foundation")
}
