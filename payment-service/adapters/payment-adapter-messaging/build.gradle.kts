plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens @Component publishers and listeners for Spring proxies
}

dependencies {
    implementation(projects.paymentService.paymentApplication)
    implementation(projects.paymentService.paymentDomain) // PaymentNotFoundException
    implementation(projects.common.commonDomain)          // PaymentStatus, PaymentOrderStatus
    // Modules of the infrastructure build (included in settings.gradle.kts): Gradle builds them from source.
    implementation("com.ilyasse.foodordering:kafka-producer")
    implementation("com.ilyasse.foodordering:kafka-consumer")
    implementation("com.ilyasse.foodordering:kafka-model") // Avro classes (PaymentRequestAvroModel, ...)
    implementation("com.ilyasse.foodordering:outbox")      // OutboxStatus given to the publisher's callback, OutboxEventWriter
    implementation(libs.springBootStarter)                  // @ConfigurationProperties for PaymentMessagingConfigData
    implementation(libs.springTx)                           // DataAccessException, caught by the request listener
}
