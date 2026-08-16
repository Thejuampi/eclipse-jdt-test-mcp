package com.jdttest.engine.project;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Finds the project a path belongs to, the way an LSP server discovers a
 * workspace: walk up from any file or directory to the nearest build marker, and
 * report which build tool it is. So a caller can hand us any path inside the
 * project (or none — then the server's working dir) instead of the exact build
 * root.
 *
 * <p>The nearest marker wins, so inside a Maven multi-module build this returns
 * the enclosing MODULE (the thing to compile), not the reactor root. Purely
 * filesystem-based: no build tool runs here.
 */
public final class ProjectDiscovery {

    public enum BuildTool { MAVEN, GRADLE }

    public record Discovered(Path root, BuildTool tool) {
    }

    private static final List<String> GRADLE_MARKERS =
            List.of("build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts");

    /**
     * The project enclosing {@code start} (a source file, a subdirectory, or the
     * build root itself), or empty if no Maven/Gradle marker is found walking up.
     */
    public Optional<Discovered> discover(Path start) {
        var dir = toDirectory(start.toAbsolutePath().normalize());
        for (var current = dir; current != null; current = current.getParent()) {
            if (Files.isRegularFile(current.resolve("pom.xml"))) {
                return Optional.of(new Discovered(current, BuildTool.MAVEN));
            }
            if (hasGradleMarker(current)) {
                return Optional.of(new Discovered(current, BuildTool.GRADLE));
            }
        }
        return Optional.empty();
    }

    private static Path toDirectory(Path path) {
        return Files.isDirectory(path) ? path : path.getParent();
    }

    private static boolean hasGradleMarker(Path dir) {
        for (var marker : GRADLE_MARKERS) {
            if (Files.isRegularFile(dir.resolve(marker))) {
                return true;
            }
        }
        return false;
    }
}
