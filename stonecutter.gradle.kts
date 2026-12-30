plugins {
    id("dev.kikugie.stonecutter")
}
stonecutter active "1.19.4"

// Build every Stonecutter node (unit tests included) and gather the release jars in dist/.
// File names come from base.archivesName in the node build scripts:
// superko-mc<minecraft>-<mod version>.jar. dist/ is a build output and is gitignored.
evaluationDependsOnChildren()

tasks.register<Sync>("dist") {
    group = "build"
    description = "Builds every Minecraft version and collects the release jars in dist/."
    into(layout.projectDirectory.dir("dist"))
    stonecutter.versions.forEach { version ->
        val node = project(":${version.project}")
        // 26.3 is unobfuscated: its jar task is the release artifact (there is no remapJar).
        val releaseJar = node.tasks.named(if (node.tasks.names.contains("remapJar")) "remapJar" else "jar")
        dependsOn(node.tasks.named("build"))
        from(releaseJar.flatMap { (it as AbstractArchiveTask).archiveFile })
    }
}
