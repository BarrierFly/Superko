pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/") { name = "Fabric" }
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
        gradlePluginPortal()
    }
    plugins {
        id("dev.kikugie.stonecutter") version "0.9.8"
        // loom-remap is the plugin for pre-unobfuscated-distribution MC versions like 1.19.4
        id("net.fabricmc.fabric-loom-remap") version "1.17.20"
        // unobfuscated-distribution MC versions (26.x) are built with the no-remap plugin
        id("net.fabricmc.fabric-loom") version "1.17.20"
    }
}

plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter {
    create(rootProject) {
        versions("1.16.5", "1.17.1", "1.18.2", "1.19.4", "1.20.1", "1.21.11")
            .buildscript("build.gradle.kts")
        versions("26.3")
            .buildscript("unobfuscated.gradle.kts")
        vcsVersion = "1.19.4"
    }
}

rootProject.name = "superko"
