plugins {
    id("buildlogic.convention.kotlin-module")
}

dependencies {
    implementation(projects.orderService.orderDomain.orderDomainCore)
    implementation(projects.orderService.orderDomain.orderApplicationService)
    implementation(projects.orderService.orderApplication)
    implementation(projects.orderService.orderDataaccess)
    implementation(projects.orderService.orderMessaging)
}
