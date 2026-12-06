plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.shidda.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.shidda.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        // Room database version. Bump ONLY with a Migration.
        // Backup files record this in metadata.json (see BackupMetadata.kt).
        buildConfigField("int", "DB_VERSION", "1")
    }

    // Phase 9 — release is signed with the debug keystore on purpose:
    // this is a personal sideload build for the user's own phone, not a
    // Play Store release. Before any public publishing, replace this
    // with a real release keystore and never commit its passwords.
    signingConfigs {
        create("release") {
            storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        // Debug: no shrinking, fastest to install from Android Studio
        // (Run ▶ or Build > Build APK(s)) for the real gym test.
        debug {
            isMinifyEnabled = false
            // Same applicationId as release on purpose: the FileProvider
            // authority and the database file stay identical, so a
            // debug APK and a release APK are interchangeable on the
            // phone (uninstall one before installing the other).
        }
        // Release: R8 shrinking ON, guarded by proguard-rules.pro
        // (BackupMetadata, Room entities, BootReceiver, RestTimerService).
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
    }
    // composeOptions.kotlinCompilerExtensionVersion removed: the
    // Compose Compiler plugin (above) now manages the compiler
    // version, and the old 1.7.5 pin is incompatible with Kotlin 2.0.
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.3.0")
    implementation("androidx.compose.material:material-icons-extended:1.7.0")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")

    // Room (Phase 1) — local SQLite, offline-first.
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // DataStore for settings (theme, default rest, timer auto-start, reminders).
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // WorkManager for scheduled / missed-workout reminders (Phase 7).
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // Explicit coroutines (was transitive only): guarantees the modern
    // multi-flow `combine` overloads used by SettingsViewModel.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Coil for exercise photos stored locally (Phase 2).
    implementation("io.coil-kt:coil-compose:2.7.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.room:room-testing:2.6.1")
}
