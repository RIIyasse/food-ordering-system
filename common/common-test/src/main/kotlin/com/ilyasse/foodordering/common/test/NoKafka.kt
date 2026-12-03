package com.ilyasse.foodordering.common.test

/**
 * Kafka addresses for the tests that keep Kafka out (listeners off, relays not running, publishers mocked). The
 * services need them to start, and application.yml has none: they come from the dev profile or the environment.
 * Nothing listens there, as before; the tests never send to Kafka.
 */
object NoKafka {
    const val BOOTSTRAP_SERVERS = "kafka-config.bootstrap-servers=localhost:9092"
    const val SCHEMA_REGISTRY_URL = "kafka-config.schema-registry-url=http://localhost:8081"
}
