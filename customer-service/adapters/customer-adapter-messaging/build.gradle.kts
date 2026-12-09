plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens the @Component and @Configuration classes for Spring proxies
}

dependencies {
    implementation(projects.customerService.customerApplication)
    // Modules of the infrastructure build (included in settings.gradle.kts): Gradle builds them from source.
    implementation("com.ilyasse.foodordering:kafka-model") // Avro classes (CustomerAvroModel, ...)
    implementation("com.ilyasse.foodordering:outbox")      // OutboxEventWriter, OutboxEventSchema
    implementation(libs.springBootStarter)                  // @ConfigurationProperties for CustomerMessagingConfigData
}
