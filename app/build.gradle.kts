plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.bombpng"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.bombpng"
        minSdk = 24
        targetSdk = 36
        // Bump versionCode on every release. Android refuses to install an update whose
        // versionCode is not higher than the installed one.
        versionCode = 2
        versionName = "1.1.0"
    }

    /**
     * In-place updates need every build of the app to be signed with the SAME key.
     * If a release keystore is supplied (via gradle properties or env vars) we use it;
     * otherwise we fall back to the debug key so CI builds are stable and repeatable.
     *
     * Provide the keystore like this (never commit it):
     *   ~/.gradle/gradle.properties
     *     BOMBPNG_KEYSTORE=/home/you/bombpng-release.jks
     *     BOMBPNG_KEYSTORE_PASSWORD=...
     *     BOMBPNG_KEY_ALIAS=bombpng
     *     BOMBPNG_KEY_PASSWORD=...
     */
    signingConfigs {
        create("release") {
            val store = providers.gradleProperty("BOMBPNG_KEYSTORE").orNull
            if (store != null) {
                storeFile = file(store)
                storePassword = providers.gradleProperty("BOMBPNG_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.gradleProperty("BOMBPNG_KEY_ALIAS").orNull
                keyPassword = providers.gradleProperty("BOMBPNG_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Always sign, so the APK can be installed over the previous version.
            signingConfig = if (providers.gradleProperty("BOMBPNG_KEYSTORE").isPresent) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.core:core-ktx:1.17.0")
    // QR generation (QRCodeWriter) + camera scanning (ScanContract) for LAN join
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    testImplementation("junit:junit:4.13.2")
}
