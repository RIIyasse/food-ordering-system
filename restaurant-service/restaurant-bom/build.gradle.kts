// Bill of materials for restaurant-service (like Maven's <dependencyManagement>).
// Consumers outside this build import it with `implementation(platform("com.ilyasse.foodordering:restaurant-bom:<version>"))`
// and get matching versions of every restaurant-service module.
plugins {
    `java-platform`
    `maven-publish`
    id("buildlogic.convention.module-versioning")
}

dependencies {
    constraints {
        api(projects.restaurantService.restaurantDomain)
        api(projects.restaurantService.restaurantApplication)
        api(projects.restaurantService.adapters.restaurantAdapterPersistence)
        api(projects.restaurantService.adapters.restaurantAdapterMessaging)
        api(projects.restaurantService.restaurantBootstrap)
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
