plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring")
}

dependencies {
    implementation(projects.orderService.orderDomain.orderApplicationService)
    implementation(projects.orderService.orderDomain.orderDomainCore) // OrderDomainException, OrderNotFoundException
    implementation(projects.orderService.orderAi)
    implementation(projects.common.commonApplication)                 // ErrorDTO
    implementation(libs.springBootStarterWeb)        // REST controllers (Spring MVC, embedded Tomcat, Jackson)
    implementation(libs.springBootStarterValidation) // @Valid on request bodies
}
