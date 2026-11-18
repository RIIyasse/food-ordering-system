plugins {
    id("buildlogic.convention.kotlin-module")
}

dependencies {
    // @ConfigurationProperties classes holding the kafka-config, kafka-producer-config and kafka-consumer-config settings.
    api(libs.springBootStarter)
    implementation(libs.kotlinReflect)
    testImplementation(libs.springBootStarterTest) // ApplicationContextRunner
}
