// Every plugin version is resolved once here, then applied without a version in the
// modules. Declaring kotlin.jvm only in a submodule fails: the Kotlin plugin is already
// on the classpath from kotlin.android, so Gradle cannot check version compatibility.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.ktlint) apply false
}
