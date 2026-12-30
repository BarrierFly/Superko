plugins {
    id("net.fabricmc.fabric-loom")
}

val minecraftVersion = stonecutter.current.version

group = property("maven.group") as String
version = property("mod.version") as String

base {
    // Release jar names carry the Minecraft version: superko-mc<minecraft>-<mod version>.jar
    archivesName.set("${property("mod.id")}-mc$minecraftVersion")
}

repositories {
    mavenCentral()
}

// 1.19.4 has the collecting/instant neighbor updaters; older versions recurse directly
// and are tagged on Level.neighborChanged / BlockStateBase.updateNeighbourShapes instead.
val legacy = !stonecutter.eval(minecraftVersion, ">=1.19")
val variant = if (legacy) "legacy" else "modern"
val javaTarget = when {
    stonecutter.eval(minecraftVersion, ">=26.3") -> 25
    stonecutter.eval(minecraftVersion, ">=1.21") -> 21
    stonecutter.eval(minecraftVersion, ">=1.18") -> 17
    stonecutter.eval(minecraftVersion, ">=1.17") -> 16
    else -> 8
}
val mixinCompatibility = "JAVA_$javaTarget"
// The mod uses only loader APIs present since 0.14.21; the dev dependency can be newer.
val loaderRange = ">=0.14.21"

java {
    // The test sources use records and run on the Gradle JVM regardless of the game target.
    // Main compilation is pinned per version through options.release below.
    sourceCompatibility = JavaVersion.toVersion(maxOf(17, javaTarget))
    targetCompatibility = JavaVersion.toVersion(maxOf(17, javaTarget))
}

loom {
    mods {
        create("superko") {
            sourceSet(sourceSets.main.get())
        }
    }
    // Unobfuscated distributions (26.3+) do not need mappings, refmaps or the legacy Mixin
    // annotation processor; the mixin configs are shipped as-is.
}

// Classes that can only exist in one updater generation (modern neighbor updaters vs. the
// legacy Level.neighborChanged/shape-update hooks) live in a variant source directory so
// the other version never has to compile mixins against missing classes.
sourceSets.main.get().java.srcDir(rootProject.file("src/main/java-$variant"))
sourceSets.main.get().resources.srcDir(rootProject.file("src/main/resources-$variant"))

dependencies {
    minecraft("com.mojang:minecraft:${property("deps.minecraft")}")
    implementation("net.fabricmc:fabric-loader:${property("deps.fabric_loader")}")

    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("it.unimi.dsi:fastutil:8.5.13")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.compileJava {
    options.release.set(javaTarget)
}

tasks.compileTestJava {
    options.release.set(17)
}

tasks.processResources {
    filteringCharset = "UTF-8"
    inputs.property("version", project.version)
    inputs.property("minecraft", minecraftVersion)
    inputs.property("java", javaTarget)
    inputs.property("loader", loaderRange)
    inputs.property("mixin_compat", mixinCompatibility)
    filesMatching("fabric.mod.json") {
        expand(
            "version" to project.version,
            "minecraft" to minecraftVersion,
            "java" to javaTarget,
            "loader" to loaderRange,
        )
    }
    filesMatching("*.mixins.json") {
        expand("mixin_compat" to mixinCompatibility)
    }
}

tasks.test {
    useJUnitPlatform()
    // The agreement tests drive the naive specification oracle, which keeps a full
    // configuration copy per moment on purpose.
    maxHeapSize = "1g"
}
