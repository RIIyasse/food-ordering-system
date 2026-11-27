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
        api(projects.orderService.orderDomain)
        api(projects.orderService.orderApplication)
        api(projects.orderService.adapters.orderAdapterRest)
        api(projects.orderService.adapters.orderAdapterPersistence)
        api(projects.orderService.adapters.orderAdapterMessaging)
        api(projects.orderService.orderBootstrap)
        api(projects.orderService.adapters.orderAdapterAi)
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
