plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens the @Configuration class for Spring's CGLIB proxy
}

dependencies {
    // @Configuration and @EnableScheduling for the services' outbox schedulers.
    implementation(libs.springBootStarter)
}
