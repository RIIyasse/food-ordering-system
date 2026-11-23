import com.github.davidmc24.gradle.plugin.avro.GenerateAvroJavaTask

buildscript {
    dependencies {
        constraints {
            // The avro plugin bundles the Avro 1.11 compiler: generate the classes with the same Avro version
            // as the runtime (libs.avro), like setting avro-maven-plugin's version to the avro version.
            classpath("org.apache.avro:avro-compiler:${libs.versions.avro.get()}")
        }
    }
}

plugins {
    id("buildlogic.convention.kotlin-module")
    // Gradle equivalent of avro-maven-plugin.
    alias(libs.plugins.avro)
}

dependencies {
    // Runtime of the classes generated from the Avro schemas (SpecificRecordBase, ...).
    api(libs.avro)
}

// Like avro-maven-plugin's <configuration>.
avro {
    stringType.set("String")              // <stringType>String</stringType>: java.lang.String instead of CharSequence
    isEnableDecimalLogicalType.set(true)  // <enableDecimalLogicalType>true</enableDecimalLogicalType>: decimal -> BigDecimal
}

// Like the <execution> with goal `schema` in phase generate-sources:
// <sourceDirectory>src/main/resources/avro</sourceDirectory>, <outputDirectory>src/main/kotlin</outputDirectory>.
val generateAvroJava = tasks.named<GenerateAvroJavaTask>("generateAvroJava") {
    setSource(file("src/main/resources/avro"))
    setOutputDir(file("src/main/kotlin"))
}

// generate-sources: the classes are generated before compilation (Kotlin first, since it also reads Java sources).
tasks.named("compileKotlin") { dependsOn(generateAvroJava) }
tasks.named<JavaCompile>("compileJava") {
    dependsOn(generateAvroJava)
    // The avro plugin adds its whole output directory (src/main/kotlin) to the Java sources, .kt files included:
    // only hand the generated .java files to javac.
    include("**/*.java")
}
