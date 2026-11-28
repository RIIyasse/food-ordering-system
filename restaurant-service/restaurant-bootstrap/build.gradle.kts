plugins {
    id("buildlogic.convention.kotlin-module")
    alias(libs.plugins.springBoot) // spring-boot-maven-plugin: bootJar, bootRun, bootBuildImage
    kotlin("plugin.spring")        // opens @Configuration and @SpringBootApplication classes for Spring's CGLIB proxies
}

dependencies {
    implementation(projects.restaurantService.restaurantDomain)
    implementation(projects.restaurantService.restaurantApplication)
    implementation(projects.restaurantService.adapters.restaurantAdapterPersistence)
    implementation(projects.restaurantService.adapters.restaurantAdapterMessaging)
    implementation(libs.springBootStarter)
    implementation(libs.springBootStarterDataJpa)    // @EnableJpaRepositories, @EntityScan, Hibernate, HikariCP
    implementation(libs.kotlinReflect)               // required by Spring for Kotlin classes (constructor binding, ...)
    runtimeOnly(libs.postgresql)                     // JDBC driver for spring.datasource

    testImplementation(libs.springBootStarterTest)   // @SpringBootTest
    testImplementation(projects.common.commonDomain) // OrderApprovalStatus, RestaurantOrderStatus
    testImplementation("com.ilyasse.foodordering:outbox")
    testImplementation("com.ilyasse.foodordering:saga")
}

// The integration tests need the PostgreSQL database of infrastructure/docker-compose/postgresql:
// `test` leaves them out so the build works without it, `integrationTest` runs only them.
tasks.test {
    useJUnitPlatform { excludeTags("integration") }
}

val integrationTest by tasks.registering(Test::class) {
    description = "Runs the tests tagged \"integration\" (needs the local PostgreSQL database)."
    group = LifecycleBasePlugin.VERIFICATION_GROUP
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("integration") }
    shouldRunAfter(tasks.test)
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
