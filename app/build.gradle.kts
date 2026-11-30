plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services") apply false
}
val emulatorHost = providers.gradleProperty("mareaEmulatorHost").orNull.orEmpty()
require(emulatorHost.matches(Regex("[a-zA-Z0-9.-]*"))) { "Usa un host sin protocolo ni puerto" }
if (file("google-services.json").isFile) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "cl.marea.app"
    compileSdk = 35
    defaultConfig { minSdk = 26; targetSdk = 35; applicationId = "cl.marea.app"; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    buildTypes {
        debug {
            buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"$emulatorHost\"")
            manifestPlaceholders["firebaseEmulatorCleartext"] = emulatorHost.isNotEmpty().toString()
        }
        release { buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"\"") }
    }
}
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
dependencies {
    implementation(project(":domain"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation(project(":hardware"))
    implementation(project(":data"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
}
