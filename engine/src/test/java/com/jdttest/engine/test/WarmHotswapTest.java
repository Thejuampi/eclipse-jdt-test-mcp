package com.jdttest.engine.test;

import java.nio.file.Files;
import java.nio.file.Path;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.jdttest.engine.compile.EcjCompiler;
import com.jdttest.engine.project.MavenClasspathResolver;
import com.jdttest.engine.project.ProjectModel;

/**
 * Proves Flavor B hotswap in the warm JVM: edit a method body, recompile just
 * that file, and the class is REDEFINED in place — same live JVM, same loader,
 * no restart. The proof is the daemon's own report ({@code redefined>=1},
 * {@code freshLoader=false}); that redefine actually swaps bytecode is a JVM
 * guarantee already shown live by the JDI demo.
 *
 * <p>Self-contained: it builds a tiny {@code hot.Widget}/{@code hot.WidgetTest}
 * project in a temp dir, borrowing only the sample's resolved JUnit jars, so it
 * never touches shared sample output.
 */
class WarmHotswapTest {

    private static final Path REPO_ROOT = Path.of(System.getProperty("user.dir")).getParent();
    private static final Path SAMPLE = REPO_ROOT.resolve("samples/sample-maven");

    @Test
    void redefinesEditedMethodBodyInPlace(@TempDir Path base) throws Exception {
        assumeTrue(Files.exists(SAMPLE.resolve("pom.xml")), "sample-maven pom must exist (for JUnit jars)");

        var mainSrc = base.resolve("src/main/java/hot");
        var testSrc = base.resolve("src/test/java/hot");
        Files.createDirectories(mainSrc);
        Files.createDirectories(testSrc);
        var widget = mainSrc.resolve("Widget.java");
        var widgetTest = testSrc.resolve("WidgetTest.java");
        Files.writeString(widget, "package hot; public class Widget { public int value() { return 1; } }");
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
        var compiler = new EcjCompiler();
        compiler.compileToDisk(java.util.List.of(widget, widgetTest), project, 21);

        var softly = new SoftAssertions();
        try (var warm = new WarmJvmManager()) {
            warm.start(project);
            var first = warm.runTest("hot.WidgetTest", null);

            // Edit the method body only (same return, extra local -> different bytecode,
            // structurally identical so redefine accepts it). Recompile just this file.
            Files.writeString(widget, "package hot; public class Widget { public int value() { int a = 1; return a; } }");
            compiler.compileToDisk(java.util.List.of(widget), project, 21);
            var second = warm.runTest("hot.WidgetTest", null);

            softly.assertThat(first.success()).as("first run passes, raw=%s", first.rawOutput()).isTrue();
            softly.assertThat(second.success()).as("second run passes, raw=%s", second.rawOutput()).isTrue();
            softly.assertThat(second.hotSwapped()).as("second run hot-swapped, raw=%s", second.rawOutput()).isTrue();
        }
        softly.assertAll();
    }
}
