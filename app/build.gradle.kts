plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
    alias(libs.plugins.aboutlibraries.android)
}

android {
    namespace = "dev.ujhhgtg.via"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.ujhhgtg.via"
        minSdk = 29
        targetSdk = 37
        versionCode = 20261227
        versionName = "7.7.0-r1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    var foundKeystore = false

    signingConfigs {
        val storeFilePath = System.getenv("ANDROID_KEYSTORE_FILE")
            ?: runCatching { project.property("ANDROID_KEYSTORE_FILE") }.getOrNull() as? String
        val storePasswordValue = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            ?: runCatching { project.property("ANDROID_KEYSTORE_PASSWORD") }.getOrNull() as? String
        val keyAliasValue = System.getenv("ANDROID_KEY_ALIAS")
            ?: runCatching { project.property("ANDROID_KEY_ALIAS") }.getOrNull() as? String
        val keyPasswordValue = System.getenv("ANDROID_KEY_PASSWORD")
            ?: runCatching { project.property("ANDROID_KEY_PASSWORD") }.getOrNull() as? String

        val keystoreFile = storeFilePath?.let(::file)
        if (keystoreFile?.isFile == true &&
            !storePasswordValue.isNullOrEmpty() &&
            !keyAliasValue.isNullOrEmpty() &&
            !keyPasswordValue.isNullOrEmpty()
        ) {
            create("release") {
                foundKeystore = true
                storeFile = keystoreFile
                storePassword = storePasswordValue
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    // compress gecko/chromium variants' native libs to make size not so horrifying, no performance impact anyways
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }

    // Chromium V8 snapshots, ICU data, and pak bundles must stay uncompressed for mmap.
    androidResources {
        noCompress += listOf("bin", "dat", "pak")
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName(if (foundKeystore) "release" else "debug")
            optimization.enable = true
        }
    }

    // The browser engine is chosen at build time. All flavors share applicationId and signing,
    // so installing one APK over the other keeps all Via-owned data (history, bookmarks, settings).
    flavorDimensions += "engine"
    productFlavors {
        create("webview") {
            dimension = "engine"
            isDefault = true
        }
        create("gecko") {
            dimension = "engine"
            versionNameSuffix = "-gecko"
            // noinspection ChromeOsAbiSupport
            ndk { abiFilters += "arm64-v8a" }
        }
        create("chromium") {
            dimension = "engine"
            versionNameSuffix = "-chromium"
            // noinspection ChromeOsAbiSupport
            ndk { abiFilters += "arm64-v8a" }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":engine-api"))
    "webviewImplementation"(project(":engine-webview"))
    "geckoImplementation"(project(":engine-gecko"))
    "chromiumImplementation"(project(":engine-chromium"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.miuix.nav)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore)

    implementation(libs.okhttp)
    implementation(platform(libs.ktor.bom))
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)

    implementation(libs.zxing.core)
    implementation(libs.tinypinyin)
    implementation(libs.selfhook)
    implementation(libs.hiddenapibypass)

    implementation(libs.aboutlibraries.core)

    testImplementation(libs.junit)
}

aboutLibraries {
    collect {
        // Custom definitions for bundled web assets that are not Gradle dependencies
        configPath = file("config")
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}
