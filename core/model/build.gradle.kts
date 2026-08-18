import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

// Pure JVM. No Android dependency, by design — see settings.gradle.kts.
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
    testImplementation(libs.junit)
}

detekt {
    buildUponDefaultConfig = true
    // This module IS the "below :app" the wall-clock ban means — no exception lives here.
    config.setFrom(files("$rootDir/config/detekt/detekt.yml", "$rootDir/config/detekt/no-wall-clock.yml"))
    // Baselines the pre-existing style findings (MagicNumber, MaxLineLength, etc.) from
    // before Detekt was wired into CI, so CI fails on NEW issues, not on already-shipped,
    // already-reviewed code getting a style opinion for the first time. Regenerate with
    // `./gradlew detektBaseline` deliberately, never to silence a genuinely new finding.
    baseline = file("$projectDir/detekt-baseline.xml")
}
