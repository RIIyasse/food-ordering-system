plugins {
    id("buildlogic.convention.kotlin-module")
    alias(libs.plugins.springBoot) // spring-boot-maven-plugin: bootJar, bootRun, bootBuildImage
    kotlin("plugin.spring")        // opens @Configuration and @SpringBootApplication classes for Spring's CGLIB proxies
}

// Mockito's jar, attached to the test JVM as a Java agent (see the Test task below).
val mockitoAgent = configurations.create("mockitoAgent")

dependencies {
    implementation(projects.orderService.orderDomain)
    implementation(projects.orderService.orderApplication)
    implementation(projects.orderService.adapters.orderAdapterRest)
    implementation(projects.orderService.adapters.orderAdapterPersistence)
    implementation(projects.orderService.adapters.orderAdapterMessaging)
    implementation(projects.orderService.adapters.orderAdapterAi)
    implementation(libs.springBootStarterWeb)        // REST controllers (Spring MVC, embedded Tomcat, Jackson)
    implementation(libs.springBootStarterDataJpa)    // @EnableJpaRepositories, @EntityScan, Hibernate, HikariCP
    implementation(libs.kotlinReflect)               // required by Spring for Kotlin classes (constructor binding, ...)
    runtimeOnly(libs.postgresql)                     // JDBC driver for spring.datasource
    implementation(libs.springBootStarterFlyway)     // runs db/migration at startup, before Hibernate validates the schema
    runtimeOnly(libs.flywayDatabasePostgresql)       // Flyway's PostgreSQL support
    implementation(libs.springBootStarterActuator)   // /actuator/health/liveness and /readiness for the Kubernetes probes, /actuator/info

    testImplementation(libs.springBootStarterTest)        // @SpringBootTest, @MockitoSpyBean, JUnit, AssertJ, Mockito
    testImplementation(libs.mockitoKotlin)                // doAnswer { }.whenever(...)
    testImplementation(libs.testcontainersPostgresql)     // the PostgreSQL the concurrency tests run against
    testImplementation(libs.testcontainersJunitJupiter)   // starts and stops the container with the test class
    testImplementation(projects.common.commonTest)        // RestartKeepsDataIT
    testImplementation("com.ilyasse.foodordering:saga")   // SagaStatus of the outbox rows
    testImplementation("com.ilyasse.foodordering:outbox") // OutboxStatus of the outbox rows
    testImplementation("com.ilyasse.foodordering:kafka-model") // CustomerAvroModel, the value of the customer events
    testImplementation(libs.springKafka)                  // the Kafka producer of CustomerEventDeliveryIT
    testImplementation(libs.kafkaAvroSerializer)          // the Avro value, as customer-service writes it
    testImplementation(libs.testcontainersKafka)          // the Kafka of CustomerEventDeliveryIT
    mockitoAgent(platform(libs.springBootBom))            // same Mockito version as the test classpath
    mockitoAgent(libs.mockitoCore) { isTransitive = false }
}

tasks.test {
    // Load Mockito as an agent at JVM start instead of letting it attach itself at runtime (see order-application).
    jvmArgs("-javaagent:${mockitoAgent.asPath}")
    jvmArgs("-Xshare:off")
    // Avro only instantiates trusted classes: main() sets this, and the tests do not go through it.
    systemProperty("org.apache.avro.SERIALIZABLE_PACKAGES", "com.ilyasse.foodordering.kafka.order.avro.model")
}

// META-INF/build-info.properties: /actuator/info shows the service's name and version. No build time, so the jar
// stays the same from one build to the next (up-to-date checks, build cache).
springBoot {
    buildInfo {
        excludes = setOf("time")
    }
}

// The dev profile adds the demo rows of db/seed-data (application-dev.yml).
tasks.bootRun {
    args("--spring.profiles.active=dev")
}

// <image><name>${project.groupId}/order.service:${project.version}</name></image>
// Builds the image with Cloud Native Buildpacks (no Dockerfile), like the Maven build-image goal. Needs a running Docker daemon.
tasks.bootBuildImage {
    imageName = "${project.group}/order.service:${project.version}"
}

// <execution><phase>install</phase><goals><goal>build-image</goal></goals></execution>
// Maven's install is Gradle's publishToMavenLocal: running it also builds the image.
// `build` stays Docker-free; build the image alone with `./gradlew :order-service:order-bootstrap:bootBuildImage`.
tasks.named("publishToMavenLocal") {
    dependsOn(tasks.bootBuildImage)
}
