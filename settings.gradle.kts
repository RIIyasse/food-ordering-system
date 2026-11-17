pluginManagement {
    plugins {
        kotlin("plugin.spring") version "2.4.21"
    }
}
rootProject.name = "foodOrderingSystem"

// The settings file is the entry point of every Gradle build.
// Its primary purpose is to define the subprojects.
// It is also used for some aspects of project-wide configuration, like managing plugins, dependencies, etc.
// https://docs.gradle.org/current/userguide/settings_file_basics.html

dependencyResolutionManagement {
    // Use Maven Central as the default repository (where Gradle will download dependencies) in all subprojects.
    @Suppress("UnstableApiUsage")
    repositories {
        mavenCentral()
    }
}

plugins {
    // Use the Foojay Toolchains plugin to automatically download JDKs required by subprojects.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
// Type-safe project accessors: depend on modules as `projects.orderService.orderDomain.orderDomainCore`
// instead of path strings, so a typo fails when the build script compiles.
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// order-service and order-domain are aggregators: they group modules but produce no jar
// (like a Maven parent with <packaging>pom</packaging>).
include(":order-service")
include(":order-service:order-bom")
include(":order-service:order-domain")
include(":order-service:order-domain:order-domain-core")
include(":order-service:order-domain:order-application-service")
include(":order-service:order-application")
include(":order-service:order-dataaccess")
include(":order-service:order-messaging")
include(":order-service:order-container")

// common is an aggregator too: it groups the modules shared by every service.
include(":common")
include(":common:common-domain")
