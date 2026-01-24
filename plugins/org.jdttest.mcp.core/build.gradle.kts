plugins {
    java
    eclipse
    application
}

application {
    mainClass.set("com.jdttest.mcp.server.MCPServer")
}

dependencies {
    // Dependencies are managed by parent project
}

// Create a fat JAR with all dependencies
tasks.register<Jar>("fatJar") {
    archiveClassifier.set("all")
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.EXCLUDE

    manifest {
        attributes("Main-Class" to "com.jdttest.mcp.server.MCPServer")
    }

    val config = configurations.runtimeClasspath.get()
    config.forEach { file ->
        if (file.isDirectory) {
            from(file)
        } else {
            from(zipTree(file).matching {
                exclude(listOf("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/LICENSE", "META-INF/NOTICE", "META-INF/*.SF", "META-INF/*.RSA"))
            })
        }
    }
    with(tasks.jar.get())
}
