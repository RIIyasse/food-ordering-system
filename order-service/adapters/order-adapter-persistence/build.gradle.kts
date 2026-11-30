plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens @Component/@Repository adapters for Spring proxies
    kotlin("plugin.jpa")    // generates the no-arg constructor JPA needs for @Entity, @Embeddable, @MappedSuperclass
    kotlin("plugin.allopen")
}

// Hibernate subclasses entities for lazy loading, so they must not be final (Kotlin classes are final by default).
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.Embeddable")
    annotation("jakarta.persistence.MappedSuperclass")
}

dependencies {
    implementation(projects.orderService.orderApplication)
    implementation(projects.orderService.orderDomain) // domain entities for the mappers, OrderStatus (via common-domain)
    implementation("com.ilyasse.foodordering:outbox") // OutboxStatus column of the outbox tables
    implementation("com.ilyasse.foodordering:saga")   // SagaStatus column of the outbox tables
    implementation(libs.springBootStarterDataJpa)
    runtimeOnly(libs.postgresql) // JDBC driver, only needed at runtime
}
