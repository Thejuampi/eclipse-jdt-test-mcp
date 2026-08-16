package com.jdttest.engine.compile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.jdttest.engine.project.ProjectModel;

/**
 * Proves the tracker recompiles what an edit affects and nothing more: the
 * changed file, its direct dependents, and their dependents (transitive), while
 * leaving unrelated files alone. Pure file scan — no compile, no classpath.
 */
class DependentsTrackerTest {

    @Test
    void pullsInTransitiveDependentsButLeavesUnrelatedFilesOut(@TempDir Path base) throws IOException {
        var mainSrc = base.resolve("src/main/java/dep");
        Files.createDirectories(mainSrc);
        var api = write(mainSrc, "Api.java", "package dep; public class Api { public int v() { return 1; } }");
        var user = write(mainSrc, "User.java", "package dep; public class User { int go() { return new Api().v(); } }");
        var chain = write(mainSrc, "Chain.java", "package dep; public class Chain { User u; }");
        var unrelated = write(mainSrc, "Unrelated.java", "package dep; public class Unrelated { int n() { return 7; } }");

        var project = new ProjectModel(base,
                base.resolve("src/main/java"), base.resolve("src/test/java"),
                base.resolve("target/classes"), base.resolve("target/test-classes"), List.of());

        var expanded = new DependentsTracker().expand(List.of(api), project);

        var softly = new SoftAssertions();
        softly.assertThat(expanded).as("keeps the changed file").contains(api);
        softly.assertThat(expanded).as("pulls in the direct dependent").contains(user);
        softly.assertThat(expanded).as("pulls in the transitive dependent").contains(chain);
        softly.assertThat(expanded).as("leaves unrelated files out").doesNotContain(unrelated);
        softly.assertAll();
    }

    private static Path write(Path dir, String name, String source) throws IOException {
        var file = dir.resolve(name);
        Files.writeString(file, source);
        return file.toAbsolutePath().normalize();
    }
}
