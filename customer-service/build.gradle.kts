plugins {
    id("buildlogic.convention.kotlin-module")
    alias(libs.plugins.springBoot) // spring-boot-maven-plugin: bootJar, bootRun, bootBuildImage
    kotlin("plugin.spring")        // opens @Configuration and @SpringBootApplication classes for Spring's CGLIB proxies
}

dependencies {
    implementation(libs.springBootStarter)
    implementation(libs.springBootStarterDataJpa)
    implementation(libs.kotlinReflect) // required by Spring for Kotlin classes (constructor binding, ...)
    runtimeOnly(libs.postgresql)
}

tasks.bootBuildImage {
    imageName = "${project.group}/customer.service:${project.version}"
}

tasks.named("publishToMavenLocal") {
    dependsOn(tasks.bootBuildImage)
}
