package com.jdttest.engine.test;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.platform.launcher.core.LauncherFactory;

import com.jdttest.engine.api.TestReport;
import com.jdttest.engine.project.ProjectModel;

/**
 * Runs one test in a fresh child JVM against the project's own test classpath.
 *
 * <p>Cold process per run for now — clean isolation, correct JVM args, immune to
 * a test that calls {@code System.exit}. The same child entry ({@code
 * JUnitRunnerMain}) is what a warm, reused JVM will host in a later phase; this
 * class then only changes how the process is kept alive.
 *
 * <p>The child gets the project's test classpath plus two entries the project
 * usually lacks: the JUnit Platform launcher jar and this engine's own classes
 * (for {@code JUnitRunnerMain}). Both are located from their code source, so it
 * works from Gradle output dirs and from a packaged jar alike.
 */
public final class TestRunner {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(2);

    private final Duration timeout;

    public TestRunner() {
        this(DEFAULT_TIMEOUT);
    }

    public TestRunner(Duration timeout) {
        this.timeout = timeout;
    }

    public TestReport run(ProjectModel project, String testClass, String testMethod) {
        var command = buildCommand(project, testClass, testMethod);
        try {
            var process = new ProcessBuilder(command).redirectErrorStream(true).start();
            var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                return timedOut(output);
            }
            return TestReportParser.parse(output);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to launch test JVM for " + testClass, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted running " + testClass, e);
        }
    }

    private List<String> buildCommand(ProjectModel project, String testClass, String testMethod) {
        var command = new ArrayList<String>();
        command.add(Jvms.javaExecutable());
        command.add("-cp");
        command.add(classpath(project));
        command.add(JUnitRunnerMain.class.getName());
        command.add(testClass);
        if (testMethod != null && !testMethod.isBlank()) {
            command.add(testMethod);
        }
        return command;
    }

    private static String classpath(ProjectModel project) {
        // LinkedHashSet: preserve order, drop duplicate entries.
        var entries = new LinkedHashSet<String>();
        for (var path : project.testClasspath()) {
            entries.add(path.toString());
        }
        entries.add(Jvms.codeSourceOf(JUnitRunnerMain.class));
        entries.add(Jvms.codeSourceOf(LauncherFactory.class));
        return String.join(File.pathSeparator, entries);
    }

    private static TestReport timedOut(String output) {
        return new TestReport(0, 0, 0, 0, 0, 0,
                List.of("test JVM timed out"), output, 0, true);
    }
}
