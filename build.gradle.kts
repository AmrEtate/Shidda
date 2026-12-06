// Top-level build file — Shidda (شدّة)
// Phase 0: Kotlin + Jetpack Compose, offline-first, no login.
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("com.google.devtools.ksp") version "2.0.20-1.0.25" apply false
    // Phase 9 fix: since Kotlin 2.0 the Compose Compiler Gradle
    // plugin is REQUIRED when compose is enabled (AGP refuses to
    // configure ':app' without it).
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
}
