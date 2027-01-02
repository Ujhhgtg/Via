plugins {
    alias(libs.plugins.android.library)
}

// The embedded de-Googled Chromium backend backed by dev.ujhhgtg:chromium-view-arm64-v8a.
android {
    namespace = "dev.ujhhgtg.via.engine.chromium"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 29
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    api(project(":engine-api"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.chromium.view.arm64)
    testImplementation(libs.junit)
}
