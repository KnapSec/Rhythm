// Every plugin version is resolved once here, then applied without a version in the
// modules. `kotlin.android` is deliberately absent: AGP 9's built-in Kotlin support
// (default since 9.0) replaces it entirely — :app and :data no longer apply it either.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ktlint) apply false
}
