import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    // AGP 9's built-in Kotlin support (default since 9.0) replaces the separate
    // org.jetbrains.kotlin.android plugin — applying it now fails the build outright
    // ("plugin is no longer required for Kotlin support since AGP 9").
    // Since Kotlin 2.0 the Compose compiler ships as a Kotlin plugin, not a separate artifact.
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

// Local, gitignored file with real secrets — see keystore.properties.example.
// Absent on every CI runner and on any machine other than Kunal's, by design:
// assembleRelease must still succeed there, just without a real signature.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.knapsec.rhythm"
    compileSdk = 37

    // Matches the installed android-37.1 platform's own build-tools revision.
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.knapsec.rhythm"
        // API 26 gives java.time natively -> no core-library desugaring needed at all.
        // It is also where notification channels became mandatory, which we rely on.
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "0.2.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Kept off until a green debug build exists; turned on deliberately later so
            // that R8 keep-rule problems surface as their own isolated change.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // No keystore.properties (every CI runner, any machine but Kunal's) -> falls
            // back to the default debug signing so assembleRelease still succeeds; the
            // resulting APK just isn't a real release artifact. Only Kunal's local build,
            // with his own keystore.properties, produces one that's actually signed.
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // Java and Kotlin targets MUST match or the build fails with
    // "Inconsistent JVM-target compatibility detected".
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    lint {
        // Same rationale as the Detekt baseline: snapshots findings that predate lint
        // being wired into CI, so CI fails on NEW issues in NEW or touched code, not on
        // every pre-existing finding at once. Regenerate deliberately with
        // `./gradlew updateLintBaseline`, never to silence a genuinely new finding.
        baseline = file("lint-baseline.xml")
    }

    // AGP 9's built-in Kotlin support treats src/*/kotlin as a default source directory
    // on its own — the explicit registrations this used to need broke outright under the
    // new DSL (old AndroidSourceSet.kotlin.srcDir() casts to a class that no longer
    // exists at runtime).

    testOptions {
        // Robolectric-run tests read real string/plural resources (Notifier does), so
        // the actual merged resource set has to be on the test classpath, not stubs.
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // JDK 17 (this project's pinned JDK) closes reflective access Robolectric
            // needs into java.* internals by default; without these the test JVM fails
            // to even start. Verified against Robolectric's own getting-started guide.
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
    // :data re-exports :core:schedule via `api`, which in turn re-exports :core:model.
    implementation(project(":data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)

    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // Room and DataStore are deliberately NOT declared here. Persistence belongs to
    // :data, which exposes repositories rather than DAOs — so a UI or receiver bug
    // cannot reach past the repository and issue its own query.
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

detekt {
    buildUponDefaultConfig = true
    // Deliberately NOT including no-wall-clock.yml: :app is where the one sanctioned
    // exception lives (AppContainer's default Clock.systemDefaultZone() parameter).
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    // See :core:model's build file for why this exists — same rationale, per module.
    baseline = file("$projectDir/detekt-baseline.xml")
}

// ⚠️ KNOWN REGRESSION from the SDK 37 / AGP 9.3.0 spike (22-08-2026), not fixed here —
// see ~/.claude/memory/Rhythm/STATE.md for the full account. detekt-gradle-plugin 1.23.8
// no longer creates per-variant tasks (detektDebug/detektRelease/detektMain) under AGP 9's
// new DSL, only a single generic `detekt` task — and that task's type-resolution mode
// appears to be silently disabled (confirmed empirically: RedundantSuspendModifier and
// InjectDispatcher, both type-resolution-dependent rules, no longer fire on code
// constructed specifically to trigger them). Structural/lexical rules (LongMethod,
// MagicNumber, CyclomaticComplexMethod, ReturnCount, etc.) still work and were verified
// still firing. A contained fix (manually wiring `classpath` on the Detekt task to the
// variant's compile classpath) was attempted and abandoned — it hits Gradle attribute
// disambiguation errors resolving `:data`'s AGP-versioned variants, and forcing it further
// risks a brittle build-script hack for a plugin/AGP combination detekt's own maintainers
// don't yet support (their tested line for AGP 9.3/Gradle 9.6 is the 2.0.0-alpha series).
// Not upgrading to that alpha as part of this spike — do that as its own deliberate,
// separate decision if type-resolution rule coverage needs to be restored.
