// Removes the image a bootBuildImage run replaces. A Docker tag only points to an image: rebuilding under the same
// tag (1.0.0-SNAPSHOT) moves the tag to the new image and leaves the old one untagged (<none>), and the buildpacks
// have no option to delete it. After a successful build, this prunes the untagged images of this module only:
// the buildpacks label each one with org.opencontainers.image.title=<module name> (order-bootstrap, ...).
// An image a container still uses is kept by `docker image prune`.
package buildlogic.convention

import javax.inject.Inject

// ExecOperations through an injected object: a task action may use it with the configuration cache.
interface InjectedExec {
    @get:Inject
    val exec: ExecOperations
}

plugins.withId("org.springframework.boot") {
    tasks.named("bootBuildImage") {
        // Local values: the action must not reference the script object, which the configuration cache cannot store.
        val exec = objects.newInstance<InjectedExec>().exec
        val pruneCommand = listOf(
            "docker", "image", "prune", "--force",
            "--filter", "dangling=true",
            "--filter", "label=org.opencontainers.image.title=${project.name}",
        )
        doLast {
            exec.exec { commandLine(pruneCommand) }
        }
    }
}
