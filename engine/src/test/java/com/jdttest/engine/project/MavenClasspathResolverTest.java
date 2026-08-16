package com.jdttest.engine.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MavenClasspathResolverTest {

    private static final Path SAMPLE =
            Path.of(System.getProperty("user.dir")).getParent().resolve("samples/sample-maven");

    @Test
    void resolvesDependencyClasspathFromMaven(@TempDir Path cache) {
        assumeTrue(Files.isRegularFile(SAMPLE.resolve("pom.xml")), "sample-maven pom.xml missing");

        var model = new MavenClasspathResolver(MavenClasspathResolver.mavenCommand(), cache).resolve(SAMPLE);

        assertThat(model.dependencyClasspath())
                .anyMatch(jar -> jar.getFileName().toString().startsWith("junit-jupiter-api"));
    }

    @Test
    void reusesCacheInsteadOfRerunningMaven(@TempDir Path project, @TempDir Path cache) throws Exception {
        Files.writeString(project.resolve("pom.xml"), "<project/>");
        var calls = new AtomicInteger();
        var resolver = new MavenClasspathResolver(dir -> {
            calls.incrementAndGet();
            return "";
        }, cache);

        resolver.resolve(project);
        resolver.resolve(project);

        assertThat(calls.get()).isEqualTo(1);
    }
}
