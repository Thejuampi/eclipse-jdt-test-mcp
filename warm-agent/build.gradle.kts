plugins {
    java
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

// Deliberately dependency-free: this jar is prepended to the warm test JVM as a
// -javaagent, so anything here would sit on the target's classpath and could
// clash with its libraries. It uses only java.lang.instrument.

tasks.jar {
    manifest {
        attributes(
            // premain stashes the Instrumentation the daemon uses to redefine classes.
            "Premain-Class" to "com.jdttest.warmagent.WarmAgent",
            "Can-Redefine-Classes" to "true",
            "Can-Retransform-Classes" to "true",
        )
    }
}
