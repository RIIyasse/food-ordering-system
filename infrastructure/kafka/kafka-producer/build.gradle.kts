plugins {
    id("buildlogic.convention.kotlin-module")
    // Opens @Component/@Configuration classes and their methods, so Spring can proxy them (no `open` needed).
    kotlin("plugin.spring")
}

dependencies {
    // Avro classes sent to Kafka (and Avro's SpecificRecordBase), exposed to the modules using the producer.
    api(projects.kafka.kafkaModel)
    // KafkaTemplate, ProducerFactory, ... (version raised to the Spring Boot BOM's, see libs.versions.toml).
    api(libs.springKafka)
    // kafka-config, kafka-producer-config settings used to build the producer.
    implementation(projects.kafka.kafkaConfigData)
    // Domain types shared by every service. Lives in the main build, included in settings.gradle.kts.
    implementation("com.ilyasse.foodordering:common-domain")
    // Serializes the Avro values and registers their schemas in the Schema Registry.
    implementation(libs.kafkaAvroSerializer)
}
