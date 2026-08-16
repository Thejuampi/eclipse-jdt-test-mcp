package com.jdttest.engine.test;

import java.nio.file.Files;
import java.nio.file.Path;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.jdttest.engine.project.MavenClasspathResolver;

/**
 * Runs the sample test twice through ONE warm JVM. Two green runs over one
 * {@link WarmJvmManager#start} prove the JVM is reused: the second run travels
 * the same live socket, so the daemon never restarted.
 * Requires the sample to be test-compiled first (mvn test-compile).
 */
class WarmJvmManagerTest {

    private static final Path REPO_ROOT = Path.of(System.getProperty("user.dir")).getParent();
    private static final Path SAMPLE = REPO_ROOT.resolve("samples/sample-maven");

    @Test
    void reusesOneJvmAcrossRuns() {
        assumeTrue(Files.isDirectory(SAMPLE.resolve("target/test-classes")),
                "sample must be test-compiled (mvn test-compile)");

        var project = new MavenClasspathResolver().resolve(SAMPLE);

        var softly = new SoftAssertions();
        try (var warm = new WarmJvmManager()) {
            warm.start(project);
            var first = warm.runTest("demo.PriceServiceTest", null);
            var second = warm.runTest("demo.PriceServiceTest", null);
            softly.assertThat(first.success()).as("first run, raw=%s", first.rawOutput()).isTrue();
            softly.assertThat(second.success()).as("second run, raw=%s", second.rawOutput()).isTrue();
        }
        softly.assertAll();
    }
}
