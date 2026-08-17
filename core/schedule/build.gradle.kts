import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Pure JVM. This is where the hardest logic in Rhythm lives — occurrence generation,
// quiet hours, DST handling, streaks — so it must stay runnable in milliseconds on the
// JVM with a fixed clock, with no emulator involved.
java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    api(project(":core:model"))
    testImplementation(libs.junit)
}
