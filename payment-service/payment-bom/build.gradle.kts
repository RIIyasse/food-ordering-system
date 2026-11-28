// Bill of materials for payment-service (like Maven's <dependencyManagement>).
// Consumers outside this build import it with `implementation(platform("com.ilyasse.foodordering:payment-bom:<version>"))`
// and get matching versions of every payment-service module.
plugins {
    `java-platform`
    `maven-publish`
    id("buildlogic.convention.module-versioning")
}

dependencies {
    constraints {
        api(projects.paymentService.paymentDomain)
        api(projects.paymentService.paymentApplication)
        api(projects.paymentService.adapters.paymentAdapterPersistence)
        api(projects.paymentService.adapters.paymentAdapterMessaging)
        api(projects.paymentService.paymentBootstrap)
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
