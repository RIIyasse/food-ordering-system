plugins {
    id("buildlogic.convention.kotlin-module")
    alias(libs.plugins.springBoot) // spring-boot-maven-plugin: bootJar, bootRun, bootBuildImage
    kotlin("plugin.spring")        // opens @Configuration and @SpringBootApplication classes for Spring's CGLIB proxies
}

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
