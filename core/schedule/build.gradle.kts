import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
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

detekt {
    buildUponDefaultConfig = true
    // This module IS the "below :app" the wall-clock ban means — no exception lives here.
    config.setFrom(files("$rootDir/config/detekt/detekt.yml", "$rootDir/config/detekt/no-wall-clock.yml"))
    // See :core:model's build file for why this exists — same rationale, per module.
    baseline = file("$projectDir/detekt-baseline.xml")
}
