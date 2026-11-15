plugins {
    kotlin("jvm") version libs.versions.kotlin apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.aboutlibraries.android) apply false
}

// Resolve GeckoView's dynamic version (160.0.+) on every build instead of caching it
// for the default 24h, so the engine stays on the newest published build automatically.
subprojects {
    configurations.configureEach {
        resolutionStrategy.cacheDynamicVersionsFor(0, "seconds")
    }
}
