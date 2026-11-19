plugins {
    id("buildlogic.convention.kotlin-module")
    // Opens @Component/@Configuration classes and their methods, so Spring can proxy them (no `open` needed).
    kotlin("plugin.spring")
}

dependencies {
    // kafka-config, kafka-consumer-config settings used to build the consumer.
    implementation(projects.kafka.kafkaConfigData)
    // @KafkaListener, ConsumerFactory, ... (version raised to the Spring Boot BOM's, see libs.versions.toml).
    api(libs.springKafka)
    // Avro's SpecificRecordBase, the type of the consumed values, exposed to the modules using the consumer.
    api(libs.avro)
    // Deserializes the Avro values (KafkaAvroDeserializer) using their schemas from the Schema Registry.
    implementation(libs.kafkaAvroSerializer)
}
