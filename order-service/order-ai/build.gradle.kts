plugins {
    id("buildlogic.convention.kotlin-module")
    kotlin("plugin.spring") // opens @Component/@Configuration classes for Spring proxies
}

dependencies {
    implementation(projects.orderService.orderDomain.orderApplicationService) // OrderNoteInterpreter output port
    implementation(projects.common.commonDomain)                             // OrderPreferences, SpiceLevel
    implementation(platform(libs.springAiBom))     // versions of every Spring AI module
    implementation(libs.springAiStarterModelOpenai) // ChatClient for OpenAI-compatible APIs (Groq, see application.yml)
    implementation(libs.kotlinReflect)              // required by Spring for Kotlin classes
    implementation(libs.jacksonModuleKotlin)        // lets BeanOutputConverter apply Kotlin default values and nullability
    testImplementation(kotlin("test"))
}
