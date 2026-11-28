plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring")
}

// Mockito's jar, attached to the test JVM as a Java agent (see the Test task below).
val mockitoAgent = configurations.create("mockitoAgent")

dependencies {
    implementation(projects.restaurantService.restaurantDomain)
    implementation(projects.common.commonDomain)
    // Infrastructure modules of the included infrastructure build (see settings.gradle.kts).
    implementation("com.ilyasse.foodordering:outbox") // OutboxStatus, OutboxScheduler, @EnableScheduling
    implementation("com.ilyasse.foodordering:saga")   // ORDER_SAGA_NAME, the type of the outbox messages
    implementation(libs.springBootStarterValidation) // Jakarta Bean Validation (@Valid, @NotNull, ...) with Hibernate Validator
    implementation(libs.springTx)                    // @Transactional
    testImplementation(kotlin("test"))
    testImplementation(libs.mockitoCore)             // mock(), when(), verify()
    testImplementation(libs.mockitoKotlin)           // whenever(), any<T>(), mock<T>() Kotlin-friendly API
    mockitoAgent(platform(libs.springBootBom))       // same Mockito version as the test classpath
    mockitoAgent(libs.mockitoCore) { isTransitive = false }
}

tasks.test {
    // Load Mockito as an agent at JVM start instead of letting it attach itself at runtime,
    // which the JDK warns about ("A Java agent has been loaded dynamically").
    jvmArgs("-javaagent:${mockitoAgent.asPath}")
    // Mockito adds classes to the bootstrap classpath, which makes the JVM print
    // "Sharing is only supported for boot loader classes"; class data sharing is only a startup optimization.
    jvmArgs("-Xshare:off")
}
