plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring")
}

dependencies {
    implementation(libs.springBootStarterWeb)        // @RestControllerAdvice, ResponseEntity, HTTP status mapping
    implementation(libs.springBootStarterValidation) // ConstraintViolationException for validation error handling
}
