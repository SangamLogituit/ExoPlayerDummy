plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.exoplayerdummy"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.exoplayerdummy"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        // Core library desugaring is required by media3-exoplayer-ima
        // It provides Java 8+ API support (java.time, etc.) on older Android versions
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // Core library desugaring - required by IMA ads SDK
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose BOM (Bill of Materials) - ensures all Compose libs use compatible versions
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    // Navigation Compose - for screen navigation
    implementation(libs.androidx.navigation.compose)

    // Lifecycle ViewModel Compose - for viewModel() in Compose
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // =========================================================================
    // Media3 ExoPlayer - Google's modern media playback library
    // =========================================================================
    // Core ExoPlayer - handles MP4, progressive downloads, buffering, track selection
    implementation(libs.androidx.media3.exoplayer)

    // HLS (HTTP Live Streaming) - Apple's adaptive streaming protocol
    // Used by most OTT platforms (Netflix, Disney+, etc.)
    implementation(libs.androidx.media3.exoplayer.hls)

    // DASH (Dynamic Adaptive Streaming over HTTP) - open standard by MPEG
    // Used by YouTube, many European broadcasters
    implementation(libs.androidx.media3.exoplayer.dash)

    // IMA (Interactive Media Ads) - Google's ad SDK integration
    // Supports VAST/VMAP ad tags for pre-roll, mid-roll, post-roll ads
    implementation(libs.androidx.media3.exoplayer.ima)

    // Media3 UI - provides PlayerView, PlayerControlView, SubtitleView
    implementation(libs.androidx.media3.ui)

    // Media3 DataSource - for custom data sources, caching
    implementation(libs.androidx.media3.datasource)

    // Media3 Common - shared utilities, MediaItem, TrackSelectionParameters
    implementation(libs.androidx.media3.common)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}