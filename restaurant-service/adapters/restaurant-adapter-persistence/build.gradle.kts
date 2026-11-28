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
    implementation(projects.restaurantService.restaurantApplication)
    implementation(projects.restaurantService.restaurantDomain) // domain entities for the mappers, OrderApprovalStatus (via common-domain)
    implementation("com.ilyasse.foodordering:outbox")      // OutboxStatus column of the outbox table
    implementation(libs.springBootStarterDataJpa)
    // Hibernate writes the outbox payload (a JSON column) with Jackson 3; the Kotlin module lets it
    // read the payload back into its data class (no no-arg constructor).
    runtimeOnly(libs.jacksonModuleKotlin)
    runtimeOnly(libs.postgresql) // JDBC driver, only needed at runtime
}
