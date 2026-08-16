plugins {
    application
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

application {
    mainClass.set("com.jdttest.mcp.Main")
}

dependencies {
    implementation(project(":engine"))

    // On the runtime classpath so WarmJvmManager can locate warm-agent.jar (via its
    // CodeSource) and launch the warm JVM with -javaagent for Flavor B hotswap.
    runtimeOnly(project(":warm-agent"))

    // Official MCP Java SDK (spec-conformant stdio transport + tool wiring).
    implementation(platform("io.modelcontextprotocol.sdk:mcp-bom:2.0.0"))
    implementation("io.modelcontextprotocol.sdk:mcp")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.26.3")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}
