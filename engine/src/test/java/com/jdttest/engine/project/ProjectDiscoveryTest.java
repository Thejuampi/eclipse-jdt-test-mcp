package com.jdttest.engine.project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.jdttest.engine.project.ProjectDiscovery.BuildTool;

/**
 * Proves discovery finds the enclosing project from a deep source path and names
 * the build tool — the workspace-discovery an LSP does, and the "hand me any
 * path" ergonomics we want on {@code load_project}. Both cases find a marker at
 * or near the start, so ancestors of the temp dir can't affect the result.
 */
class ProjectDiscoveryTest {

    @Test
    void findsNearestMavenModuleFromADeepSourceFile(@TempDir Path base) throws IOException {
        // Reactor root with a pom, and a nested module with its own pom + a source file.
        Files.writeString(base.resolve("pom.xml"), "<project/>");
        var module = base.resolve("module-a");
        var source = module.resolve("src/main/java/dep/Api.java");
        Files.createDirectories(source.getParent());
        Files.writeString(module.resolve("pom.xml"), "<project/>");
        Files.writeString(source, "package dep; class Api {}");

        var found = new ProjectDiscovery().discover(source);

        var softly = new SoftAssertions();
        softly.assertThat(found).as("a project is discovered").isPresent();
        softly.assertThat(found.map(ProjectDiscovery.Discovered::root))
                .as("nearest module wins, not the reactor root").hasValue(module);
        softly.assertThat(found.map(ProjectDiscovery.Discovered::tool))
                .as("build tool is Maven").hasValue(BuildTool.MAVEN);
        softly.assertAll();
    }

    @Test
    void detectsGradleFromABuildScript(@TempDir Path base) throws IOException {
        var project = base.resolve("gr");
        Files.createDirectories(project);
        Files.writeString(project.resolve("build.gradle.kts"), "");

        var found = new ProjectDiscovery().discover(project);

        // Marker sits at the start dir, so this cannot be swayed by ancestor build files.
        var softly = new SoftAssertions();
        softly.assertThat(found.map(ProjectDiscovery.Discovered::root)).as("root is the script dir").hasValue(project);
        softly.assertThat(found.map(ProjectDiscovery.Discovered::tool)).as("build tool is Gradle").hasValue(BuildTool.GRADLE);
        softly.assertAll();
    }
}
