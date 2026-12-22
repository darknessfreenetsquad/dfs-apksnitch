plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.dfs.appsnitch"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dfs.appsnitch"
        // Support Android 5.0+; this app contains no native libraries.
        minSdk = 21
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }

    // Build one universal APK instead of device-specific ABI APKs.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
