// Removes the images that bootBuildImage replaces. A Docker tag only points to an image: rebuilding under the same
// tag (1.0.0-SNAPSHOT) moves the tag to the new image and leaves the old one untagged (<none>), and the buildpacks
// have no option to delete it. The root task pruneReplacedImages (root build.gradle.kts) prunes them once, after
// every bootBuildImage of the build: a prune while another image is still being written breaks that write
// ("read/write on closed pipe" with the containerd image store), and the images build in parallel.
package buildlogic.convention

plugins.withId("org.springframework.boot") {
    val bootBuildImage = tasks.named("bootBuildImage")
    bootBuildImage.configure { finalizedBy(":pruneReplacedImages") }
    rootProject.tasks.named("pruneReplacedImages") { mustRunAfter(bootBuildImage) }
}
