plugins {
    id("buildlogic.convention.kotlin-module")
}

dependencies {
    implementation(projects.orderService.orderDomain.orderApplicationService)
}
