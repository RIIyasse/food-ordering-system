plugins {
    id("buildsrc.convention.kotlin-module")
    kotlin("plugin.spring")
}

dependencies {
    implementation(projects.orderService.orderDomain.orderDomainCore)
    implementation(projects.common.commonDomain)
    implementation(libs.springBootStarterValidation) // Jakarta Bean Validation (@Valid, @NotNull, ...) with Hibernate Validator
    implementation(libs.springTx)                    // @Transactional
    testImplementation(kotlin("test"))
}
repositories {
    mavenCentral()
}