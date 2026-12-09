package com.ilyasse.foodordering.common.test

/**
 * Kafka addresses for the tests that keep Kafka out (listeners off). The services need them to start, and
 * application.yml has none: they come from the dev profile or the environment. Nothing listens at the brokers' address;
 * the tests never send to Kafka. The Schema Registry is Confluent's in-memory one: each service registers the schemas
 * of its outbox events at startup, and does not start without them.
 */
object NoKafka {
    const val BOOTSTRAP_SERVERS = "kafka-config.bootstrap-servers=localhost:9092"
    const val SCHEMA_REGISTRY_URL = "kafka-config.schema-registry-url=mock://no-kafka"
}
