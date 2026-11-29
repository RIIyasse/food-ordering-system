plugins {
    id("buildlogic.convention.kotlin-module")
}

dependencies {
    // SagaStep's type parameters are bounded by Event, so the services implementing it need common-domain too.
    api("com.ilyasse.foodordering:common-domain")
}
