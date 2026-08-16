package com.jdttest.engine.project;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A resolved project: source roots, output dirs, and the dependency jars.
 * Convention-based Maven layout for now (Gradle joins in a later phase).
 *
 * <p>The dependency classpath comes from a one-time Maven resolve (cached);
 * everything else is derived from the project root, so no build tool runs on
 * the edit loop.
 */
public record ProjectModel(
        Path root,
        Path mainSourceRoot,
        Path testSourceRoot,
        Path mainOutput,
        Path testOutput,
        List<Path> dependencyClasspath) {

    /** Classpath to compile a main source: dependencies plus the project's own main output. */
    public List<Path> compileClasspath() {
        var classpath = new ArrayList<Path>(dependencyClasspath);
        classpath.add(mainOutput);
        return List.copyOf(classpath);
    }

    /** Classpath to compile or run a test: dependencies plus both output dirs. */
    public List<Path> testClasspath() {
        var classpath = new ArrayList<Path>(dependencyClasspath);
        classpath.add(mainOutput);
        classpath.add(testOutput);
        return List.copyOf(classpath);
    }
}
