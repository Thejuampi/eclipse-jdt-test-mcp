package com.jdttest.engine.test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.jdttest.engine.compile.EcjCompiler;
import com.jdttest.engine.project.MavenClasspathResolver;
import com.jdttest.engine.project.ProjectModel;

/**
 * Proves a failing test reports WHERE it failed, not just that it failed: the
 * report must carry the user-code {@code file:line} frame so a harness can jump
 * straight to the broken assertion. This is the actionable half of "run one test
 * instantly" — a red bar with no location is nearly useless to an AI editor.
 */
class TestFailureReportTest {

    private static final Path REPO_ROOT = Path.of(System.getProperty("user.dir")).getParent();
    private static final Path SAMPLE = REPO_ROOT.resolve("samples/sample-maven");

    @Test
    void surfacesFileAndLineOfFailingAssertion(@TempDir Path base) throws Exception {
        assumeTrue(Files.exists(SAMPLE.resolve("pom.xml")), "sample-maven pom must exist (for JUnit jars)");

        var mainSrc = base.resolve("src/main/java/hot");
        var testSrc = base.resolve("src/test/java/hot");
        Files.createDirectories(mainSrc);
        Files.createDirectories(testSrc);
        var widget = mainSrc.resolve("Widget.java");
        var widgetTest = testSrc.resolve("WidgetTest.java");
        // value() returns 2, the test asserts 1 -> guaranteed failure with a real location.
        Files.writeString(widget, "package hot; public class Widget { public int value() { return 2; } }");
        Files.writeString(widgetTest, """
                package hot;
                import org.junit.jupiter.api.Test;
                import static org.junit.jupiter.api.Assertions.assertEquals;
                class WidgetTest {
                    @Test void value() { assertEquals(1, new Widget().value()); }
                }
                """);

        var deps = new MavenClasspathResolver().resolve(SAMPLE).dependencyClasspath();
        var project = new ProjectModel(
                base,
                base.resolve("src/main/java"),
                base.resolve("src/test/java"),
                base.resolve("target/classes"),
                base.resolve("target/test-classes"),
                deps);
        new EcjCompiler().compileToDisk(List.of(widget, widgetTest), project, 21);

        var softly = new SoftAssertions();
        try (var warm = new WarmJvmManager()) {
            warm.start(project);
            var report = warm.runTest("hot.WidgetTest", null);
            var failures = String.join("\n", report.failures());

            softly.assertThat(report.success()).as("run is red, raw=%s", report.rawOutput()).isFalse();
            softly.assertThat(report.failed()).as("one failure counted").isEqualTo(1);
            softly.assertThat(failures).as("failure carries file:line, failures=%s", failures)
                    .contains("WidgetTest.java:");
        }
        softly.assertAll();
    }
}
