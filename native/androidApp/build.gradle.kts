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
        // Deliberately independent of the installed production application!
        applicationId = if (isolatedLayoutPreview.get()) "web.id.askstudio.markvacy.nativepreview.layout" else "web.id.askstudio.markvacy.nativepreview"
        manifestPlaceholders["previewLabel"] = if (isolatedLayoutPreview.get()) "Markvacy Layout Preview" else "Markvacy Native"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "2.0.0-preview.3"
    }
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
    implementation(project(":shared"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui:1.9.4")
    implementation("androidx.compose.runtime:runtime:1.9.4")
}
