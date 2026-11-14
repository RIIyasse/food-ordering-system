plugins {
    id("buildsrc.convention.kotlin-module")
}

dependencies {
    implementation(projects.orderService.orderDomain.orderApplicationService)
}
