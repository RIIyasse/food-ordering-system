plugins {
    id("buildlogic.convention.kotlin-module")
}

dependencies {
    implementation(libs.springBootStarterDataJpa) // HibernateProxy, for BaseEntity's equals/hashCode
}
