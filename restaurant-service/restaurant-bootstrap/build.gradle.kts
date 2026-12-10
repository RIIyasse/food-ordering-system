plugins {
    id("buildlogic.convention.kotlin-module")
    id("buildlogic.convention.boot-image") // removes the image a bootBuildImage run replaces
    alias(libs.plugins.springBoot) // spring-boot-maven-plugin: bootJar, bootRun, bootBuildImage
    kotlin("plugin.spring")        // opens @Configuration and @SpringBootApplication classes for Spring's CGLIB proxies
}

// Mockito's jar, attached to the test JVM as a Java agent (see the Test task below).
val mockitoAgent = configurations.create("mockitoAgent")

dependencies {
    implementation(projects.restaurantService.restaurantDomain)
    implementation(projects.restaurantService.restaurantApplication)
    implementation(projects.restaurantService.adapters.restaurantAdapterPersistence)
    implementation(projects.restaurantService.adapters.restaurantAdapterMessaging)
    // No REST API, but the Kubernetes probes call the Actuator health endpoints over HTTP: they need a web server.
    implementation(libs.springBootStarterWeb)
    implementation(libs.springBootStarterDataJpa)    // @EnableJpaRepositories, @EntityScan, Hibernate, HikariCP
    implementation(libs.kotlinReflect)               // required by Spring for Kotlin classes (constructor binding, ...)
    runtimeOnly(libs.postgresql)                     // JDBC driver for spring.datasource
    implementation(libs.springBootStarterFlyway)     // runs db/migration at startup, before Hibernate validates the schema
    runtimeOnly(libs.flywayDatabasePostgresql)       // Flyway's PostgreSQL support
    implementation(libs.springBootStarterActuator)   // /actuator/health/liveness and /readiness for the Kubernetes probes, /actuator/info

    testImplementation(libs.springBootStarterTest)        // @SpringBootTest, @MockitoBean, @MockitoSpyBean, JUnit, AssertJ
    testImplementation(libs.mockitoKotlin)                // doAnswer { }.whenever(...)
    testImplementation(libs.testcontainersPostgresql)     // the PostgreSQL the approval request tests run against
    testImplementation(libs.testcontainersJunitJupiter)   // starts and stops the container with the test class
    testImplementation(projects.common.commonTest)        // RestartKeepsDataIT
    testImplementation(projects.common.commonDomain)      // OrderApprovalStatus, RestaurantOrderStatus
    testImplementation("com.ilyasse.foodordering:outbox") // OutboxEventWriter
    testImplementation("com.ilyasse.foodordering:kafka-model") // RestaurantApprovalResponseAvroModel, the value of the responses
    testImplementation(libs.kafkaAvroSerializer)          // reads the responses back (KafkaAvroDeserializer)
    testImplementation("com.ilyasse.foodordering:saga")   // ORDER_SAGA_NAME
    mockitoAgent(platform(libs.springBootBom))            // same Mockito version as the test classpath
    mockitoAgent(libs.mockitoCore) { isTransitive = false }
}

// The integration tests start their own PostgreSQL with Testcontainers; they are skipped when Docker is not running.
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

// <image><name>${project.groupId}/restaurant.service:${project.version}</name></image>
// Builds the image with Cloud Native Buildpacks (no Dockerfile), like the Maven build-image goal. Needs a running Docker daemon.
tasks.bootBuildImage {
    imageName = "${project.group}/restaurant.service:${project.version}"
}

// Maven's install is Gradle's publishToMavenLocal: running it also builds the image.
// `build` stays Docker-free; build the image alone with `./gradlew :restaurant-service:restaurant-bootstrap:bootBuildImage`.
tasks.named("publishToMavenLocal") {
    dependsOn(tasks.bootBuildImage)
}
