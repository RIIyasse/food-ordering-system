// Build logic shared by every build of the project (the main build and infrastructure), like a Maven parent POM
// that several projects inherit from: the convention plugins in src/main/kotlin and the version catalog in
// gradle/libs.versions.toml. Each build includes it with `pluginManagement { includeBuild("…/build-logic") }`.
dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositories {
        mavenCentral()
    }
    // gradle/libs.versions.toml is picked up automatically as `libs` here.
}

rootProject.name = "build-logic"
