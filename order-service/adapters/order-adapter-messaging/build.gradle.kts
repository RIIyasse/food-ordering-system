plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens @Component publishers and listeners for Spring proxies
}

dependencies {
    implementation(projects.orderService.orderApplication)
    implementation(projects.orderService.orderDomain) // Order and its domain events
    // Kafka modules of the infrastructure build (included in settings.gradle.kts): Gradle builds them from source.
    implementation("com.ilyasse.foodordering:kafka-producer")
    implementation("com.ilyasse.foodordering:kafka-consumer")
    implementation("com.ilyasse.foodordering:kafka-model") // Avro classes (PaymentRequestAvroModel, ...)
    implementation(libs.springBootStarter)                  // @ConfigurationProperties for OrderMessagingConfigData
    implementation("com.ilyasse.foodordering:outbox")       // OutboxStatus passed to the outbox callback
    implementation(libs.springBootStarterJackson)           // ObjectMapper to read the outbox payloads
    // Reads the payloads back into their Kotlin data classes (no no-arg constructor).
    runtimeOnly(libs.jacksonModuleKotlin)
}
