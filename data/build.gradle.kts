import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    // AGP 9's built-in Kotlin support replaces org.jetbrains.kotlin.android — see :app's
    // build file for the full rationale.
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.knapsec.rhythm.data"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Room schemas are committed to source control so that every migration can be
        // tested against the real previous schema rather than a remembered one.
        ksp { arg("room.schemaLocation", "$projectDir/schemas") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // AGP 9's built-in Kotlin support treats src/*/kotlin as a default source directory
    // on its own — see :app's build file for the full rationale.

    // Makes the committed schemas available to migration tests.
    //
    // Not `sourceSets["androidTest"].assets.srcDir(...)` — that is a real AGP 9.3.0 bug in
    // com.android.library modules, not a mistake here: the Kotlin-DSL-generated `.assets`
    // extension property casts the retrieved source set to the old
    // `com.android.build.gradle.api.AndroidLibrarySourceSet` interface, which the actual
    // runtime object (`DefaultAndroidLibrarySourceSet_Decorated`) no longer implements
    // under AGP 9's built-in-Kotlin/new DSL — confirmed by reproducing the identical
    // ClassCastException on a bare `sourceSets.getByName("main").assets` probe, i.e. it is
    // not specific to `androidTest` or to this one call site. `withGroovyBuilder` routes
    // through Groovy's dynamic dispatch instead of Kotlin's compiled static cast, which
    // reaches the object's real `getAssets()` method directly and sidesteps the bug.
    sourceSets.getByName("androidTest").withGroovyBuilder {
        getProperty("assets").withGroovyBuilder {
            "srcDir"("$projectDir/schemas")
        }
    }

    testOptions {
        unitTests.all {
            // Same JDK 17 module-access requirement Robolectric needs in :app — see the
            // comment there for the full rationale.
            it.jvmArgs(
                "--add-opens=java.base/java.lang=ALL-UNNAMED",
                "--add-opens=java.base/java.util=ALL-UNNAMED",
                "--add-opens=java.base/java.io=ALL-UNNAMED",
                "--add-opens=java.base/java.net=ALL-UNNAMED",
                "--add-opens=java.base/java.security=ALL-UNNAMED",
                "--add-opens=java.base/java.text=ALL-UNNAMED",
                "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    api(project(":core:schedule"))

    implementation(libs.androidx.core.ktx)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    // Real in-memory Room DB in a Robolectric-run unit test needs this on the `test`
    // classpath too, not only `androidTest` — the two run in different JVMs/processes.
    testImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
}

detekt {
    buildUponDefaultConfig = true
    // This module IS the "below :app" the wall-clock ban means — no exception lives here.
    config.setFrom(files("$rootDir/config/detekt/detekt.yml", "$rootDir/config/detekt/no-wall-clock.yml"))
    // See :core:model's build file for why this exists — same rationale, per module.
    baseline = file("$projectDir/detekt-baseline.xml")
}
