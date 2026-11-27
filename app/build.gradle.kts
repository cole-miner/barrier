plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/*
 * Release signing. The keystore and its passwords live OUTSIDE the repo, in
 * ~/.gradle/gradle.properties (BARRIER_RELEASE_*). Every published release
 * must be signed with the same key, or Android refuses to install it as an
 * update. If the properties are missing (e.g. a fresh clone), release builds
 * come out unsigned rather than silently signed with some other key.
 */
val releaseStoreFile: String? = providers.gradleProperty("BARRIER_RELEASE_STORE_FILE").orNull

android {
    namespace = "com.cole.barrier"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.cole.barrier"
        minSdk = 26
        targetSdk = 37
        // Bump BOTH for every release: versionCode must always increase
        // (Android uses it to decide what's an update), versionName is for humans.
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = providers.gradleProperty("BARRIER_RELEASE_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("BARRIER_RELEASE_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("BARRIER_RELEASE_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true // generates BuildConfig.DEBUG, used to show debug-only tools
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Persistent settings (blocking on/off, blocked app list)
    implementation(libs.androidx.datastore.preferences)

    // Camera + QR decoding
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.mlkit.vision)
    implementation(libs.mlkit.barcode.scanning)

    // QR generation
    implementation(libs.zxing.core)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
}
