plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.moonzydev.moonzycode"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.moonzydev.moonzycode"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
        ndk { abiFilters += listOf("arm64-v8a") }
        buildConfigField("String", "GITHUB_CLIENT_ID", "\"Ov23libo47egBpiVQ4kn\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}

dependencies {
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
}
