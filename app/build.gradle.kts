plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

base { archivesName.set("Shalaby") }

android {
    namespace = "com.drivedeck.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.drivedeck.app"
        minSdk = 26
        targetSdk = 35
        // Published 1.0.0 builds used versionCode 1. CI builds use 1000 + run number so
        // every GitHub build is newer than any local test build (110).
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()?.let { 1000 + it } ?: 120
        versionName = "1.4.0"
    }

    signingConfigs {
        create("release") {
            // Supplied by environment (local build or GitHub Actions secrets)
            val ks = System.getenv("DRIVEDECK_KEYSTORE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("DRIVEDECK_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("DRIVEDECK_KEY_ALIAS") ?: "drivedeck"
                keyPassword = System.getenv("DRIVEDECK_KEY_PASSWORD") ?: System.getenv("DRIVEDECK_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val rel = signingConfigs.getByName("release")
            signingConfig = when {
                rel.storeFile != null -> rel
                // CI production builds must never fall back to the debug key.
                System.getenv("REQUIRE_RELEASE_SIGNING") == "true" ->
                    throw GradleException("Release signing required, but DRIVEDECK_KEYSTORE is not available.")
                else -> signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    androidResources { generateLocaleConfig = false }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Screenshot tests (render the UI on the JVM, no device needed)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.46.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.46.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// Use a pre-downloaded Robolectric runtime when available (avoids Maven Central rate limits)
tasks.withType<Test>().configureEach {
    System.getenv("ROBOLECTRIC_DEPS_DIR")?.let {
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", it)
    }
}
