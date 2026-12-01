plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring")
}

dependencies {
    implementation(projects.customerService.customerApplication)
    implementation(projects.customerService.customerDomain) // CustomerDomainException, CustomerNotFoundException
    implementation(projects.common.commonApplication)       // ErrorDTO, GlobalExceptionHandler
    implementation(libs.springBootStarterWeb)        // REST controllers (Spring MVC, embedded Tomcat, Jackson)
    implementation(libs.springBootStarterValidation) // @Valid on request bodies
}
