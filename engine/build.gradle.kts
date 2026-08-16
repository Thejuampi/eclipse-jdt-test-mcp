plugins {
    java
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    // Keep parameter names for reflection-friendly diagnostics / test discovery.
    options.compilerArgs.add("-parameters")
    // com.sun.jdi lives in the jdk.jdi tool module, not on the default classpath
    // root set — pull it in so the hotswap layer can attach to a live JVM.
    options.compilerArgs.addAll(listOf("--add-modules", "jdk.jdi"))
}

tasks.test {
    useJUnitPlatform()
    // Same module needed at runtime for the JDI attach demo.
    jvmArgs("--add-modules", "jdk.jdi")
}

dependencies {
    // ECJ standalone batch compiler (JSR-199). Deliberately NOT
    // org.eclipse.jdt.core: that drags in the Equinox/workspace runtime we are
    // dropping. Rich DOM/bindings, if ever needed, belong in :lsp-server only.
    implementation("org.eclipse.jdt:ecj:3.46.0")

    // JUnit Platform launcher on the runtime classpath: run_test locates this jar
    // (via its CodeSource) and adds it to the child test JVM, which otherwise only
    // carries the project's own jupiter (build tools normally supply the launcher).
    implementation(platform("org.junit:junit-bom:5.11.4"))
    implementation("org.junit.platform:junit-platform-launcher")

    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.26.3")

    // Warm-JVM hotswap agent, test-only: WarmJvmManager locates this jar via its
    // CodeSource and passes it as -javaagent so redefineClasses (Flavor B) works.
    // Engine MAIN never compiles against it — the daemon reaches it reflectively.
    testRuntimeOnly(project(":warm-agent"))
}
