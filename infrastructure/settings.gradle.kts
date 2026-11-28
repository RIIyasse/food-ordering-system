pluginManagement {
    // Same convention plugins (buildlogic.convention.*) as the main build.
    includeBuild("../build-logic")
    plugins {
        kotlin("plugin.spring") version "2.4.21"
    }
}

// infrastructure is its own Gradle build (like a separate Maven project with its own parent POM).
// It builds on its own (`cd infrastructure && ./gradlew build`) and does not depend on the main project.
// The main project uses it through `includeBuild("infrastructure")` in its settings.gradle.kts.
rootProject.name = "infrastructure"

// The main build, for the common modules (com.ilyasse.foodordering:common-domain, ...): Gradle builds them from
// source instead of looking for a published jar. The main build includes this one too; Gradle allows the cycle
// between the builds as long as their modules do not depend on each other in a loop.
includeBuild("..")

dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositories {
        mavenCentral()
        // Confluent artifacts (kafka-avro-serializer, schema registry client) are not on Maven Central.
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
    // Same version catalog as the main build (Spring Boot, Kotlin, test libraries, Kafka).
    versionCatalogs {
        create("libs") {
            from(files("../build-logic/gradle/libs.versions.toml"))
        }
    }
}

plugins {
    // Downloads the JDK required by the toolchain (Java 25) if it is not installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// kafka is an aggregator (like a Maven <packaging>pom</packaging> module): it groups the Kafka modules, no jar.
include(":kafka")
include(":kafka:kafka-config-data")
include(":kafka:kafka-consumer")
include(":kafka:kafka-producer")
include(":kafka:kafka-model")

// Outbox pattern: OutboxStatus, OutboxScheduler and the scheduling configuration.
include(":outbox")
// Saga constants shared by the services taking part in the order saga.
include(":saga")
