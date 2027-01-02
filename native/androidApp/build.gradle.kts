plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val isolatedLayoutPreview = providers.gradleProperty("markvacyIsolatedLayoutPreview").map(String::toBoolean).orElse(false)
android {
    namespace = "id.askstudio.markvacy"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        // Keep the Native application ID unchanged so existing local collections survive updates.
        applicationId = "web.id.askstudio.markvacy.nativepreview.full"
        manifestPlaceholders["appLabel"] = "Markvacy"
        minSdk = 24
        targetSdk = 35
        versionCode = 14
        versionName = "2.0.1"
        ndk { abiFilters += if (providers.gradleProperty("markvacyEmulator").orNull == "true") "x86_64" else "arm64-v8a" }
    }
    packaging { jniLibs { useLegacyPackaging = true } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.1")
    testImplementation("junit:junit:4.13.2")
    implementation(project(":shared"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui:1.9.4")
    implementation("androidx.compose.runtime:runtime:1.9.4")
}

