plugins {
    id("com.gradleup.shadow") version "9.3.1" // bStats
    id("java-library")
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

group = "pl.szczerbal"
version = "0.3.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    implementation("org.bstats:bstats-bukkit:3.2.1") // bStats

    // Compile against the latest 1.21 API — uses only APIs available since 1.20.1,
    // so the plugin runs on all targeted versions without runtime issues.
    compileOnly("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")
    compileOnly("net.luckperms:api:5.4")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

sourceSets {
    main {
        java {
            setSrcDirs(listOf("src/main/java", "src/v1_20/java"))
        }
        resources {
            setSrcDirs(listOf("src/main/resources"))
        }
    }
}

tasks {
    // ============================================================
    // bStats Configuration (START)
    // ============================================================
    shadowJar {
        archiveFileName.set("ChatModifier-${project.version}.jar")
        configurations = project.configurations.runtimeClasspath.map { setOf(it) }

        dependencies {
            // Only merge bStats into the final jar, no other dependencies
            exclude { it.moduleGroup != "org.bstats" }
        }

        // Relocate bStats into the plugin's package to avoid conflicts with other
        // plugins using bStats
        relocate("org.bstats", project.group.toString())
    }

    build {
        dependsOn(shadowJar)
    }
    // ============================================================
    // bStats Configuration (END)
    // ============================================================

    runServer {
        minecraftVersion("1.20.6")
        jvmArgs("-Xms1G", "-Xmx4G")
    }

    processResources {
        val props = mapOf("version" to version)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }
}

// ── Convenience run tasks ────────────────────────────────────────────────────

fun registerRunTask(name: String, mcVersion: String) {
    tasks.register(name) {
        group = "paper"
        description = "Runs the server on Minecraft $mcVersion"
        doFirst { tasks.runServer.get().minecraftVersion(mcVersion) }
        finalizedBy("runServer")
    }
}

// 1.20.x  (Paper ships 1.20.1, 1.20.2, 1.20.4, 1.20.6 as separate builds)
registerRunTask("runServer_1_20_1", "1.20.1")
registerRunTask("runServer_1_20_2", "1.20.2")
registerRunTask("runServer_1_20_4", "1.20.4")
registerRunTask("runServer_1_20_6", "1.20.6")

// 1.21.x
registerRunTask("runServer_1_21_1", "1.21.1")
registerRunTask("runServer_1_21_3", "1.21.3")
registerRunTask("runServer_1_21_4", "1.21.4")
