plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring")
}

dependencies {
    implementation(projects.orderService.orderApplication)
    implementation(projects.orderService.orderDomain) // OrderDomainException, OrderNotFoundException
    implementation(projects.common.commonApplication)                 // ErrorDTO
    implementation(libs.springBootStarterWeb)        // REST controllers (Spring MVC, embedded Tomcat, Jackson)
    implementation(libs.springBootStarterValidation) // @Valid on request bodies
    runtimeOnly(libs.jacksonModuleKotlin)            // reads the JSON bodies into Kotlin classes (no no-arg constructor)
}
