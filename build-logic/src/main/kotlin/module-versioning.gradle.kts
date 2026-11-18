// Sets this module's version from a `<module-name>.version` key.
// The key is looked up in this module's gradle.properties, then in each parent folder's, up to the root,
// so a service can declare all of its module versions in one file (like a Maven parent POM's <properties>).
//
// The files are read explicitly because Gradle 9.x deprecated (and Gradle 10 removes) the implicit
// lookup of properties declared in a parent project's gradle.properties.
package buildlogic.convention

import java.util.Properties

val versionKey = "${project.name}.version"

val declaredVersion: String? =
    generateSequence(project.projectDir) { dir -> dir.parentFile.takeIf { dir != rootDir } }
        .map { it.resolve("gradle.properties") }
        .filter { it.isFile }
        .firstNotNullOfOrNull { file ->
            // providers.fileContents makes the configuration cache notice when the file changes.
            val text = providers.fileContents(objects.fileProperty().fileValue(file)).asText.get()
            Properties().apply { load(text.reader()) }.getProperty(versionKey)
        }

version = declaredVersion
    ?: error("Missing '$versionKey' for project '${project.path}'. Declare it in a parent gradle.properties.")
