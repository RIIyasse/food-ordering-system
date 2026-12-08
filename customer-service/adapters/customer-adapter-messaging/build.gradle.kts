plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens @Component publishers for Spring proxies
}

dependencies {
    implementation(projects.customerService.customerApplication)
    // Modules of the infrastructure build (included in settings.gradle.kts): Gradle builds them from source.
    implementation("com.ilyasse.foodordering:kafka-producer")
    implementation("com.ilyasse.foodordering:kafka-model") // Avro classes (CustomerAvroModel, ...)
    implementation("com.ilyasse.foodordering:outbox")      // OutboxStatus given to the publisher's callback, OutboxEventWriter
    implementation(libs.springBootStarter)                  // @ConfigurationProperties for CustomerMessagingConfigData
}
