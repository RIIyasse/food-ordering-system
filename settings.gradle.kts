pluginManagement {
    // Convention plugins (buildlogic.convention.*) shared with the infrastructure build.
    includeBuild("build-logic")
    plugins {
        kotlin("plugin.spring") version "2.4.21"
        kotlin("plugin.jpa") version "2.4.21"
        kotlin("plugin.allopen") version "2.4.21"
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
        // Confluent artifacts are not on Maven Central. Needed here too: a module that depends on an infrastructure
        // Kafka module resolves its transitive dependencies (kafka-avro-serializer, ...) with this build's repositories.
        maven("https://packages.confluent.io/maven/") {
            name = "confluent"
            // Only look up Confluent artifacts here: the io.confluent groups, plus Confluent's own
            // builds of Apache Kafka (versions ending in -ccs, e.g. kafka-clients:8.4.1-ccs).
            content {
                includeGroupByRegex("io\\.confluent(\\..*)?")
                includeVersionByRegex("org\\.apache\\.kafka", ".*", ".*-ccs")
            }
        }
    }
    // Shared version catalog, also used by the infrastructure build.
    versionCatalogs {
        create("libs") {
            from(files("build-logic/gradle/libs.versions.toml"))
        }
    }
}

plugins {
    // Use the Foojay Toolchains plugin to automatically download JDKs required by subprojects.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
// Type-safe project accessors: depend on modules as `projects.orderService.orderDomain`
// instead of path strings, so a typo fails when the build script compiles.
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// order-service is an aggregator: it groups modules but produces no jar
// (like a Maven parent with <packaging>pom</packaging>).
include(":order-service")
include(":order-service:order-bom")
include(":order-service:order-domain")
include(":order-service:order-application")
// adapters is an aggregator too: it groups the adapter modules (the outside of the hexagon).
include(":order-service:adapters")
include(":order-service:adapters:order-adapter-rest")
include(":order-service:adapters:order-adapter-persistence")
include(":order-service:adapters:order-adapter-messaging")
include(":order-service:adapters:order-adapter-ai")
include(":order-service:order-bootstrap")

// payment-service: same layout as order-service (domain, application, adapters, bootstrap, bom).
include(":payment-service")
include(":payment-service:payment-bom")
include(":payment-service:payment-domain")
include(":payment-service:payment-application")
include(":payment-service:adapters")
include(":payment-service:adapters:payment-adapter-persistence")
include(":payment-service:adapters:payment-adapter-messaging")
include(":payment-service:payment-bootstrap")

// restaurant-service: same layout as order-service (domain, application, adapters, bootstrap, bom).
include(":restaurant-service")
include(":restaurant-service:restaurant-bom")
include(":restaurant-service:restaurant-domain")
include(":restaurant-service:restaurant-application")
include(":restaurant-service:adapters")
include(":restaurant-service:adapters:restaurant-adapter-persistence")
include(":restaurant-service:adapters:restaurant-adapter-messaging")
include(":restaurant-service:restaurant-bootstrap")

// common is an aggregator too: it groups the modules shared by every service.
include(":common")
include(":common:common-domain")
include(":common:common-application")
include(":common:common-test") // test support (RestartKeepsDataIT), used as testImplementation only

// infrastructure is a separate Gradle build with its own settings, versions and modules (kafka and its modules).
// Including it lets modules here depend on its modules by coordinates, e.g.
// `implementation("com.ilyasse.foodordering:kafka-producer")`, and Gradle builds them from source.
includeBuild("infrastructure")

// customer-service: same layout as order-service (domain, application, adapters, bootstrap, bom).
include(":customer-service")
include(":customer-service:customer-bom")
include(":customer-service:customer-domain")
include(":customer-service:customer-application")
include(":customer-service:adapters")
include(":customer-service:adapters:customer-adapter-rest")
include(":customer-service:adapters:customer-adapter-persistence")
include(":customer-service:adapters:customer-adapter-messaging")
include(":customer-service:customer-bootstrap")