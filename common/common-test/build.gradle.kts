// Test support shared by the services' bootstrap modules (testImplementation only, never in a service jar).
plugins {
    id("buildlogic.convention.kotlin-module")
}

dependencies {
    implementation(libs.springBootStarterTest)     // SpringApplicationBuilder, JUnit Jupiter, AssertJ
    implementation(libs.testcontainersPostgresql)  // PostgreSQLContainer
    implementation("com.ilyasse.foodordering:outbox") // OutboxStatus, for TwoRelays
}
