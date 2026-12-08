// Test support shared by the services' bootstrap modules (testImplementation only, never in a service jar).
plugins {
    id("buildlogic.convention.kotlin-module")
}

dependencies {
    implementation(libs.springBootStarterTest)     // SpringApplicationBuilder, JUnit Jupiter, AssertJ
    implementation(libs.testcontainersPostgresql)  // PostgreSQLContainer
    implementation(libs.testcontainersKafka)       // ConfluentKafkaContainer, for OutboxCdcPlatform
    implementation(libs.springBootStarterJackson)  // the connector's configuration, sent to Kafka Connect as JSON
    implementation("com.ilyasse.foodordering:outbox") // OutboxStatus, for TwoRelays
}
