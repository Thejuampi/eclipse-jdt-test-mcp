package com.jdttest.engine.test;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.Locale;

/** Small helpers for launching child JVMs: the java binary and jar locations. */
final class Jvms {

    private Jvms() {
    }

    /** Absolute path to the {@code java} binary of the running JVM. */
    static String javaExecutable() {
        var bin = Path.of(System.getProperty("java.home"), "bin");
        var windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        return bin.resolve(windows ? "java.exe" : "java").toString();
    }

    /** Filesystem location a class was loaded from (a jar or a classes dir). */
    static String codeSourceOf(Class<?> type) {
        try {
            var location = type.getProtectionDomain().getCodeSource().getLocation();
            return Path.of(location.toURI()).toString();
        } catch (URISyntaxException e) {
            throw new IllegalStateException("Cannot locate code source of " + type, e);
        }
    }
}
