// Bill of materials for order-service (like Maven's <dependencyManagement>).
// Consumers outside this build import it with `implementation(platform("com.ilyasse.foodordering:order-bom:<version>"))`
// and get matching versions of every order-service module.
plugins {
    `java-platform`
    `maven-publish`
    id("buildlogic.convention.module-versioning")
}

dependencies {
    constraints {
        api(projects.orderService.orderDomain.orderDomainCore)
        api(projects.orderService.orderDomain.orderApplicationService)
        api(projects.orderService.orderApplication)
        api(projects.orderService.orderDataaccess)
        api(projects.orderService.orderMessaging)
        api(projects.orderService.orderContainer)
        api(projects.orderService.orderAi)
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["javaPlatform"])
            artifactId = project.name
        }
    }
}
