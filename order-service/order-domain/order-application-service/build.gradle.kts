plugins {
    id("buildsrc.convention.kotlin-module")
}

dependencies {
    implementation(projects.orderService.orderDomain.orderDomainCore)
    implementation(libs.springBootStarterValidation) // Jakarta Bean Validation (@Valid, @NotNull, ...) with Hibernate Validator
    implementation(libs.springTx)                    // @Transactional
    implementation(projects.common.commonDomain)
}
