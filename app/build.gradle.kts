import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    // Since Kotlin 2.0 the Compose compiler ships as a Kotlin plugin, not a separate artifact.
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.knapsec.rhythm"
    compileSdk = 36

    // Pinned deliberately: AGP 8.10 defaults to build-tools 35.0.0, which is NOT installed
    // on this machine, and there is no sdkmanager to fetch it.
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "com.knapsec.rhythm"
        // API 26 gives java.time natively -> no core-library desugaring needed at all.
        // It is also where notification channels became mandatory, which we rely on.
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    sourceSets["main"].kotlin.srcDir("src/main/kotlin")
    sourceSets["test"].kotlin.srcDir("src/test/kotlin")
    sourceSets["androidTest"].kotlin.srcDir("src/androidTest/kotlin")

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
