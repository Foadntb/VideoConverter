plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.videoconverter"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.videoconverter"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "0.2"

        // The maintained FFmpegKit fork only ships arm64-v8a binaries.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.core:core-ktx:1.15.0")

    // FFmpegKit (community-maintained fork, LGPL "full" variant). Pinned version.
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full:6.0.3")
}
