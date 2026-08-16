package com.jdttest.engine.compile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.jdttest.engine.project.MavenClasspathResolver;
import com.jdttest.engine.project.ProjectModel;

/**
 * compileToDisk writes each emitted class to the right output dir by its source
 * origin: main sources to target/classes, test sources to target/test-classes.
 */
class EcjCompilerDiskTest {

    private static final Path REPO_ROOT = Path.of(System.getProperty("user.dir")).getParent();
    private static final Path SAMPLE = REPO_ROOT.resolve("samples/sample-maven");

    @Test
    void routesMainAndTestClassesToTheirOutputs(@TempDir Path out) {
        assumeTrue(Files.exists(SAMPLE.resolve("pom.xml")), "sample-maven pom must exist");

        var deps = new MavenClasspathResolver().resolve(SAMPLE);
        var mainOut = out.resolve("classes");
        var testOut = out.resolve("test-classes");
        var project = new ProjectModel(
                SAMPLE,
                SAMPLE.resolve("src/main/java"),
                SAMPLE.resolve("src/test/java"),
                mainOut,
                testOut,
                deps.dependencyClasspath());
        var main = SAMPLE.resolve("src/main/java/demo/PriceService.java");
        var test = SAMPLE.resolve("src/test/java/demo/PriceServiceTest.java");

        var result = new EcjCompiler().compileToDisk(List.of(main, test), project, 21);

        var softly = new SoftAssertions();
        softly.assertThat(result.success()).as("compile success").isTrue();
        softly.assertThat(mainOut.resolve("demo/PriceService.class")).as("main class").exists();
        softly.assertThat(testOut.resolve("demo/PriceServiceTest.class")).as("test class").exists();
        softly.assertAll();
    }
}
