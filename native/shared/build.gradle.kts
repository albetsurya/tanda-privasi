plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
kotlin {
    jvmToolchain(17)
    androidLibrary {
        namespace = "id.askstudio.markvacy.shared"
        compileSdk = 36
        minSdk = 24
        buildToolsVersion = "36.0.0"
        androidResources.enable = true
    }
    jvm("desktop")
    // Xcode frameworks can only be compiled and linked on macOS.
    if (System.getProperty("os.name").startsWith("Mac")) {
        listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach {
            it.binaries.framework {
                baseName = "MarkvacyShared"
                isStatic = true
            }
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        androidMain.dependencies { implementation("androidx.activity:activity-compose:1.10.1") }
        getByName("desktopMain").dependencies { implementation(compose.desktop.currentOs) }
        getByName("desktopTest").dependencies {
            implementation(compose.desktop.currentOs)
            implementation(compose.desktop.uiTestJUnit4)
        }
    }
}
compose.desktop { application { mainClass = "markvacy.DesktopMainKt" } }

compose.resources { packageOfResClass = "markvacy.resources" }
