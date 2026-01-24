plugins {
    eclipse
}

group = "com.jdttest.mcp"
version = "1.0.0"

// Configure all projects
allprojects {
    repositories {
        mavenCentral()
        maven {
            setUrl("https://repo.eclipse.org/content/repositories/releases/")
        }
        maven {
            setUrl("https://repo.eclipse.org/content/repositories/maven_central/")
        }
    }
}

// Configure Eclipse plugin projects - use afterEvaluate for proper configuration
subprojects.forEach { subproject ->
    if (subproject.name.startsWith("org.jdttest.mcp")) {
        subproject.apply(plugin = "java")
        subproject.apply(plugin = "eclipse")

        subproject.afterEvaluate {
            // Configure Java compatibility
            subproject.extensions.configure<JavaPluginExtension> {
                sourceCompatibility = JavaVersion.VERSION_21
                targetCompatibility = JavaVersion.VERSION_21
            }

            // Configure dependencies
            subproject.dependencies.apply {
                // Eclipse JDT Core for compilation
                add("implementation", "org.eclipse.jdt:org.eclipse.jdt.core:3.39.0")
                add("implementation", "org.eclipse.platform:org.eclipse.core.runtime:3.31.100")
                add("implementation", "org.eclipse.platform:org.eclipse.core.resources:3.21.0")
                add("implementation", "org.eclipse.platform:org.eclipse.core.jobs:3.15.100")
                add("implementation", "org.eclipse.platform:org.eclipse.equinox.common:3.19.0")
                add("implementation", "org.eclipse.platform:org.eclipse.osgi:3.20.0")

                // JUnit 5 for testing
                add("implementation", platform("org.junit:junit-bom:5.11.4"))
                add("implementation", "org.junit.jupiter:junit-jupiter-api")
                add("implementation", "org.junit.jupiter:junit-jupiter-engine")
                add("implementation", "org.junit.jupiter:junit-jupiter-params")
                add("implementation", "org.junit.platform:junit-platform-launcher")
                add("implementation", "org.junit.platform:junit-platform-engine")
                add("implementation", "org.junit.platform:junit-platform-suite-engine")

                // JaCoCo for code coverage
                add("implementation", "org.jacoco:org.jacoco.core:0.8.12")
                add("implementation", "org.jacoco:org.jacoco.report:0.8.12")

                // JSON processing
                add("implementation", "com.google.code.gson:gson:2.11.0")

                // Logging
                add("implementation", "org.slf4j:slf4j-api:2.0.16")
                add("implementation", "org.slf4j:slf4j-simple:2.0.16")

                // Testing
                add("testImplementation", "org.junit.jupiter:junit-jupiter")
                add("testImplementation", "org.mockito:mockito-core:5.14.2")
                add("testImplementation", "org.mockito:mockito-junit-jupiter:5.14.2")
                add("testImplementation", "org.assertj:assertj-core:3.26.3")
                add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
            }

            // Configure tests
            subproject.tasks.withType<Test> {
                useJUnitPlatform()
            }

            // Configure Eclipse project to use MANIFEST.MF
            subproject.extensions.configure<org.gradle.plugins.ide.eclipse.model.EclipseModel> {
                project {
                    buildCommand("org.eclipse.pde.ManifestBuilder")
                    buildCommand("org.eclipse.pde.SchemaBuilder")
                }
            }

            // Configure Java compilation
            subproject.tasks.withType<JavaCompile> {
                options.encoding = "UTF-8"
                options.compilerArgs.add("-parameters")
            }
        }
    }
}

// Root project configuration
eclipse {
    project {
        name = "eclipse-jdt-test-mcp"
        comment = "Eclipse JDT Test MCP Server"
    }
}
