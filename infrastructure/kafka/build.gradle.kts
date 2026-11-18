plugins {
    // Aggregator module (child of infrastructure): has a version, but no sources and no jar.
    // Its modules are listed in infrastructure/settings.gradle.kts.
    id("buildlogic.convention.module-versioning")
}
