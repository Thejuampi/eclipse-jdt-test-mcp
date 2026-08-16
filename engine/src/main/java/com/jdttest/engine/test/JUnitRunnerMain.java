package com.jdttest.engine.test;

import java.util.ArrayList;
import java.util.List;

import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.junit.platform.launcher.listeners.TestExecutionSummary;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;

/**
 * Runs one test class or method inside a fresh child JVM and prints a
 * machine-readable summary the parent ({@code TestRunner}) parses back.
 *
 * <p>Kept dependency-light on purpose: it only touches the JUnit Platform
 * launcher, so it loads cleanly on the target's own test classpath. This is the
 * same executor a warm JVM will host later; for now each run is a cold process,
 * which buys clean isolation (a test calling {@code System.exit} can't kill us).
 *
 * <p>Args: {@code <testClass> [testMethod]}. Output goes to stdout as lines
 * prefixed {@code JDTTEST-} so incidental test prints never confuse the parser.
 */
public final class JUnitRunnerMain {

    private JUnitRunnerMain() {
    }

    public static void main(String[] args) {
        if (args.length < 1 || args[0].isBlank()) {
            System.out.println("JDTTEST-ERROR missing test class");
            return;
        }
        var testMethod = args.length > 1 ? args[1] : "";
        System.out.print(runToText(args[0], testMethod));
        System.out.flush();
    }

    /**
     * Run the test and return the {@code JDTTEST-} summary lines as text. Used
     * directly by the cold process (via {@code main}) and reflectively by the
     * warm daemon, which loads this class in a fresh child loader per run — a
     * String return crosses that classloader boundary cleanly.
     */
    public static String runToText(String testClass, String testMethod) {
        var selector = testMethod == null || testMethod.isBlank()
                ? selectClass(testClass)
                : selectMethod(testClass, testMethod);
        LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(selector)
                .build();

        var listener = new SummaryGeneratingListener();
        var launcher = LauncherFactory.create();
        launcher.execute(request, listener);
        return render(listener.getSummary());
    }

    private static String render(TestExecutionSummary summary) {
        var text = new StringBuilder();
        text.append("JDTTEST-RESULT")
                .append(" found=").append(summary.getTestsFoundCount())
                .append(" succeeded=").append(summary.getTestsSucceededCount())
                .append(" failed=").append(summary.getTestsFailedCount())
                .append(" aborted=").append(summary.getTestsAbortedCount())
                .append(" skipped=").append(summary.getTestsSkippedCount())
                .append(" timeMs=").append(summary.getTimeFinished() - summary.getTimeStarted())
                .append('\n');
        for (var failure : summary.getFailures()) {
            var name = failure.getTestIdentifier().getDisplayName();
            var exception = failure.getException();
            text.append("JDTTEST-FAIL ").append(oneLine(name)).append(" | ").append(oneLine(String.valueOf(exception))).append('\n');
            for (var frame : userFrames(exception)) {
                text.append("JDTTEST-FRAME ").append(frame).append('\n');
            }
        }
        return text.toString();
    }

    /**
     * Stack frames worth showing: the user's test and project code, framework
     * noise stripped. Each frame's {@code toString} is {@code
     * pkg.Class.method(File.java:line)} — the {@code file:line} a harness needs to
     * jump to the failing assertion (and the app frames beneath it). If filtering
     * leaves nothing (e.g. an all-framework trace), keep the top frame so we always
     * report SOME location.
     */
    private static List<String> userFrames(Throwable exception) {
        if (exception == null) {
            return List.of();
        }
        var trace = exception.getStackTrace();
        var frames = new ArrayList<String>();
        for (var element : trace) {
            if (element.getFileName() == null || element.getLineNumber() < 0) {
                continue; // synthetic/native frame, no location to offer
            }
            if (isFramework(element.getClassName())) {
                continue;
            }
            frames.add(element.toString());
            if (frames.size() >= 6) {
                break;
            }
        }
        if (frames.isEmpty() && trace.length > 0) {
            frames.add(trace[0].toString());
        }
        return frames;
    }

    private static final List<String> FRAMEWORK_PREFIXES = List.of(
            "java.", "javax.", "jdk.", "sun.", "com.sun.",
            "org.junit.", "org.opentest4j.", "org.assertj.", "org.mockito.",
            "org.apiguardian.", "net.bytebuddy.", "com.jdttest.");

    private static boolean isFramework(String className) {
        for (var prefix : FRAMEWORK_PREFIXES) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String oneLine(String text) {
        var flat = text.replaceAll("\\s+", " ").strip();
        return flat.length() > 300 ? flat.substring(0, 300) + "…" : flat;
    }
}
