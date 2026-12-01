// Bill of materials for customer-service (like Maven's <dependencyManagement>).
// Consumers outside this build import it with `implementation(platform("com.ilyasse.foodordering:customer-bom:<version>"))`
// and get matching versions of every customer-service module.
plugins {
    `java-platform`
    `maven-publish`
    id("buildlogic.convention.module-versioning")
}

dependencies {
    constraints {
        api(projects.customerService.customerDomain)
        api(projects.customerService.customerApplication)
        api(projects.customerService.adapters.customerAdapterRest)
        api(projects.customerService.adapters.customerAdapterPersistence)
        api(projects.customerService.adapters.customerAdapterMessaging)
        api(projects.customerService.customerBootstrap)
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
