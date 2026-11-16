// Shared setup for every publishable Kotlin library module (like a Maven parent POM's <build>).
package buildsrc.convention

plugins {
    id("buildsrc.convention.kotlin-jvm")        // Kotlin plugin, Java toolchain, JUnit platform
    id("buildsrc.convention.module-versioning") // version from the parent gradle.properties
    `java-library`                              // adds the `api(...)` configuration
    `maven-publish`
}

// Version catalogs are not generated as `libs` accessors inside buildSrc plugins, so look it up by name.
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    testImplementation(platform(libs.findLibrary("junitBom").get()))
    testImplementation(kotlin("test"))
    testImplementation(platform(libs.findLibrary("assertjBom").get()))
    testImplementation(libs.findLibrary("assertjCore").get()) // assertThat(...) fluent assertions
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifactId = project.name
        }
    }
}

// Print where this module's jar is at the end of `build` (Gradle has no Maven-style reactor summary).
tasks.named("build") {
    // Local values (not script-level ones) so the action does not capture the script object,
    // which the configuration cache cannot store.
    val moduleSummary = "${project.name} ${project.version}"
    val jarFile = project.tasks.named<Jar>("jar").flatMap { it.archiveFile }
    val buildRootDir = project.rootDir
    doLast {
        println("Built $moduleSummary -> ${jarFile.get().asFile.relativeTo(buildRootDir)}")
    }
}
