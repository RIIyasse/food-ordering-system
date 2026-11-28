plugins {
    id("buildlogic.convention.kotlin-module")
    alias(libs.plugins.springBoot) // spring-boot-maven-plugin: bootJar, bootRun, bootBuildImage
    kotlin("plugin.spring")        // opens @Configuration and @SpringBootApplication classes for Spring's CGLIB proxies
}

dependencies {
    implementation(projects.paymentService.paymentDomain)
    implementation(projects.paymentService.paymentApplication)
    implementation(projects.paymentService.adapters.paymentAdapterPersistence)
    implementation(projects.paymentService.adapters.paymentAdapterMessaging)
    implementation(libs.springBootStarter)
    implementation(libs.springBootStarterDataJpa)    // @EnableJpaRepositories, @EntityScan, Hibernate, HikariCP
    implementation(libs.kotlinReflect)               // required by Spring for Kotlin classes (constructor binding, ...)
    runtimeOnly(libs.postgresql)                     // JDBC driver for spring.datasource

    testImplementation(libs.springBootStarterTest)   // @SpringBootTest
    testImplementation(projects.common.commonDomain) // PaymentStatus, PaymentOrderStatus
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

// <image><name>${project.groupId}/payment.service:${project.version}</name></image>
// Builds the image with Cloud Native Buildpacks (no Dockerfile), like the Maven build-image goal. Needs a running Docker daemon.
tasks.bootBuildImage {
    imageName = "${project.group}/payment.service:${project.version}"
}

// Maven's install is Gradle's publishToMavenLocal: running it also builds the image.
// `build` stays Docker-free; build the image alone with `./gradlew :payment-service:payment-bootstrap:bootBuildImage`.
tasks.named("publishToMavenLocal") {
    dependsOn(tasks.bootBuildImage)
}
