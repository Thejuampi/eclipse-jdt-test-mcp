package com.jdttest.engine.project;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Resolves a Maven project's dependency classpath, once, and caches it to disk
 * by {@code pom.xml} hash. Maven never runs on the edit loop — only when the
 * dependencies (the pom) actually change.
 *
 * <p>The Maven call is injectable so the cache behavior is testable without a
 * real {@code mvn} process.
 */
public final class MavenClasspathResolver {

    /** Runs the dependency resolve, returning a {@code File.pathSeparator}-joined jar list. */
    @FunctionalInterface
    public interface ClasspathCommand {
        String resolveDependencies(Path projectDir) throws IOException, InterruptedException;
    }

    private final ClasspathCommand command;
    private final Path cacheDir;

    public MavenClasspathResolver() {
        this(mavenCommand(), defaultCacheDir());
    }

    public MavenClasspathResolver(ClasspathCommand command, Path cacheDir) {
        this.command = command;
        this.cacheDir = cacheDir;
    }

    public ProjectModel resolve(Path projectDir) {
        try {
            return model(projectDir, dependencyClasspath(projectDir));
        } catch (IOException e) {
            throw new UncheckedIOException("Classpath resolution failed for " + projectDir, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted resolving classpath for " + projectDir, e);
        }
    }

    private List<Path> dependencyClasspath(Path projectDir) throws IOException, InterruptedException {
        var cacheFile = cacheDir.resolve(pomHash(projectDir) + ".cp");
        String raw;
        if (Files.isRegularFile(cacheFile)) {
            raw = Files.readString(cacheFile, StandardCharsets.UTF_8);
        } else {
            raw = command.resolveDependencies(projectDir);
            Files.createDirectories(cacheDir);
            Files.writeString(cacheFile, raw, StandardCharsets.UTF_8);
        }
        return parse(raw);
    }

    private static List<Path> parse(String raw) {
        var trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        var paths = new ArrayList<Path>();
        for (var entry : trimmed.split(File.pathSeparator)) {
            if (!entry.isBlank()) {
                paths.add(Path.of(entry.strip()));
            }
        }
        return List.copyOf(paths);
    }

    private static ProjectModel model(Path projectDir, List<Path> dependencyClasspath) {
        return new ProjectModel(
                projectDir,
                projectDir.resolve("src/main/java"),
                projectDir.resolve("src/test/java"),
                projectDir.resolve("target/classes"),
                projectDir.resolve("target/test-classes"),
                dependencyClasspath);
    }

    private static String pomHash(Path projectDir) throws IOException {
        var pom = projectDir.resolve("pom.xml");
        if (!Files.isRegularFile(pom)) {
            throw new IOException("No pom.xml in " + projectDir);
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(pom)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** The production resolver: {@code mvn dependency:build-classpath} with test scope. */
    public static ClasspathCommand mavenCommand() {
        return MavenClasspathResolver::runMaven;
    }

    private static String runMaven(Path projectDir) throws IOException, InterruptedException {
        var output = Files.createTempFile("jdttest-cp", ".txt");
        try {
            var process = new ProcessBuilder(mavenCommandLine(output))
                    .directory(projectDir.toFile())
                    .redirectErrorStream(true)
                    .start();
            var log = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            var exit = process.waitFor();
            if (exit != 0) {
                throw new IOException("mvn dependency:build-classpath failed (" + exit + "):\n" + log);
            }
            return Files.readString(output, StandardCharsets.UTF_8);
        } finally {
            Files.deleteIfExists(output);
        }
    }

    private static List<String> mavenCommandLine(Path outputFile) {
        var line = new ArrayList<String>();
        if (isWindows()) {
            // mvn is a .cmd on Windows; run it through the shell so PATH resolves it.
            line.add("cmd.exe");
            line.add("/c");
        }
        line.add("mvn");
        line.add("-q");
        line.add("dependency:build-classpath");
        line.add("-Dmdep.outputFile=" + outputFile.toAbsolutePath());
        line.add("-DincludeScope=test");
        return line;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    private static Path defaultCacheDir() {
        return Path.of(System.getProperty("user.home"), ".jdttest", "classpath");
    }
}
