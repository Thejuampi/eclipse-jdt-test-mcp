package com.jdttest.engine.test;

import java.nio.file.Files;
import java.nio.file.Path;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.jdttest.engine.project.MavenClasspathResolver;

/**
 * Runs the sample project's own test in a child JVM and checks the parsed report.
 * Requires the sample to be test-compiled first (mvn test-compile).
 */
class TestRunnerTest {

    private static final Path REPO_ROOT = Path.of(System.getProperty("user.dir")).getParent();
    private static final Path SAMPLE = REPO_ROOT.resolve("samples/sample-maven");

    @Test
    void runsSampleTestInChildJvm() {
        assumeTrue(Files.isDirectory(SAMPLE.resolve("target/test-classes")),
                "sample must be test-compiled (mvn test-compile)");

        var project = new MavenClasspathResolver().resolve(SAMPLE);
        var report = new TestRunner().run(project, "demo.PriceServiceTest", null);

        var softly = new SoftAssertions();
        softly.assertThat(report.found()).as("found").isEqualTo(1);
        softly.assertThat(report.succeeded()).as("succeeded").isEqualTo(1);
        softly.assertThat(report.failed()).as("failed").isZero();
        softly.assertThat(report.success()).as("success, raw=%s", report.rawOutput()).isTrue();
        softly.assertAll();
    }
}
