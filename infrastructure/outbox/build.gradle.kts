plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens the @Configuration and @Transactional classes for Spring's CGLIB proxies
}

dependencies {
    // @Configuration and @EnableScheduling for the services' outbox schedulers.
    implementation(libs.springBootStarter)
    // OutboxEventWriter: the Avro records it takes, their serializer, and the insert in the caller's transaction.
    api(libs.avro)
    implementation(libs.kafkaAvroSerializer)
    implementation(projects.kafka.kafkaConfigData) // the Schema Registry's address
    implementation(libs.springJdbc)
    implementation(libs.springTx)

    testImplementation(libs.springBootStarterTest) // ApplicationContextRunner
}
