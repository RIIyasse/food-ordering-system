// One HTML test report for every module:
//   ./gradlew testAggregateTestReport
// Runs each module's tests, then writes build/reports/tests/test/aggregated-results/index.html.
plugins {
    base                      // the aggregate report needs the root's build directory and lifecycle tasks
    `test-report-aggregation`
}

dependencies {
    // Every module with code. Parent folders (common, order-service, adapters) have no variants to
    // aggregate and would fail the resolution; a new module is picked up as soon as it has a src folder.
    subprojects.filter { it.file("src").isDirectory }.forEach { testReportAggregation(project(it.path)) }
}

// Every module is listed above, so there is no need to walk their dependencies. Walking them would also
// fail: the Spring libraries take their versions from each module's BOM, which does not apply here.
configurations.aggregateTestReportResults { isTransitive = false }

reporting {
    reports {
        register<AggregateTestReport>("testAggregateTestReport") {
            testSuiteName = "test" // the default `test` task of each module
        }
    }
}

// Removes the untagged images that bootBuildImage left when it moved a tag to a new image. Each bootBuildImage
// (convention plugin boot-image) runs this once at the end of the build, after all of them. Only the images of Spring
// Boot's buildpacks are removed; an image that a container still uses is kept.
tasks.register<Exec>("pruneReplacedImages") {
    group = "build"
    description = "Removes the untagged images that bootBuildImage replaced."
    commandLine(
        "docker", "image", "prune", "--force",
        "--filter", "dangling=true",
        "--filter", "label=org.springframework.boot.version",
    )
}

// Module dependency graph (main code only; test dependencies are left out).
//   ./gradlew moduleGraph
// Writes build/reports/module-graph/module-graph.md (Mermaid: renders on GitHub/GitLab and in IntelliJ's Markdown preview)
// and build/reports/module-graph/module-graph.dot (Graphviz: `dot -Tsvg module-graph.dot -o module-graph.svg`).

val mainConfigurations = setOf("api", "implementation", "compileOnly", "runtimeOnly")

// Read every module's declared project dependencies once all modules are configured.
val moduleEdges = provider {
    subprojects.flatMap { module ->
        module.configurations
            .filter { it.name in mainConfigurations }
            .flatMap { conf -> conf.dependencies.withType<ProjectDependency>().map { module.path to it.path } }
    }.distinct().sortedWith(compareBy({ it.first }, { it.second }))
}

tasks.register("moduleGraph") {
    group = "help"
    description = "Writes the dependency graph between modules as Mermaid and Graphviz files."

    val edges = moduleEdges
    val outDir = layout.buildDirectory.dir("reports/module-graph")
    inputs.property("edges", edges)
    outputs.dir(outDir)

    doLast {
        fun id(path: String) = path.removePrefix(":").replace(':', '_').replace('-', '_')
        fun label(path: String) = path.substringAfterLast(':')

        val mermaid = edges.get().joinToString("\n", "```mermaid\ngraph TD\n", "\n```\n") { (from, to) ->
            "    ${id(from)}[\"${label(from)}\"] --> ${id(to)}[\"${label(to)}\"]"
        }
        val dot = edges.get().joinToString("\n", "digraph modules {\n    rankdir=TB;\n    node [shape=box];\n", "\n}\n") { (from, to) ->
            "    \"${label(from)}\" -> \"${label(to)}\";"
        }

        val dir = outDir.get().asFile.apply { mkdirs() }
        dir.resolve("module-graph.md").writeText(mermaid)
        dir.resolve("module-graph.dot").writeText(dot)
        println(mermaid)
        println("Written to ${dir.absolutePath}")
    }
}
