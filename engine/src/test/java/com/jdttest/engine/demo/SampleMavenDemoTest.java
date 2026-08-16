package com.jdttest.engine.demo;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder.request;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

import com.jdttest.engine.compile.EcjCompiler;
import com.jdttest.engine.hotswap.JdiHotswap;

/**
 * End-to-end demo against the real {@code samples/sample-maven} project:
 * run one test fast, change a variable via the live debugger, and hot-swap a
 * method into the running app without restarting it.
 *
 * <p>Requires the sample built first ({@code mvn -f samples/sample-maven/pom.xml
 * test-compile}); otherwise the tests skip.
 */
class SampleMavenDemoTest {

    private static final Path REPO_ROOT = Path.of(System.getProperty("user.dir")).getParent();
    private static final Path SAMPLE = REPO_ROOT.resolve("samples/sample-maven");
    private static final Path MAIN_CLASSES = SAMPLE.resolve("target/classes");
    private static final Path TEST_CLASSES = SAMPLE.resolve("target/test-classes");

    @Test
    void runsSingleTestFast() throws Exception {
        assumeTrue(Files.isDirectory(TEST_CLASSES),
                "Build the sample first: mvn -f samples/sample-maven/pom.xml test-compile");

        var loader = new URLClassLoader(
                new URL[] {MAIN_CLASSES.toUri().toURL(), TEST_CLASSES.toUri().toURL()},
                getClass().getClassLoader());
        var previous = Thread.currentThread().getContextClassLoader();
        var startedNanos = System.nanoTime();

        var listener = new SummaryGeneratingListener();
        try {
            Thread.currentThread().setContextClassLoader(loader);
            var launcher = LauncherFactory.create();
            launcher.registerTestExecutionListeners(listener);
            launcher.execute(request().selectors(selectClass("demo.PriceServiceTest")).build());
        } finally {
            Thread.currentThread().setContextClassLoader(previous);
            loader.close();
        }

        var summary = listener.getSummary();
        var elapsedMs = (System.nanoTime() - startedNanos) / 1_000_000;
        System.err.println("[demo] ran demo.PriceServiceTest: "
                + summary.getTestsSucceededCount() + " passed, "
                + summary.getTestsFailedCount() + " failed, in " + elapsedMs + " ms");

        var softly = new SoftAssertions();
        softly.assertThat(summary.getTestsSucceededCount()).as("passed").isEqualTo(1L);
        softly.assertThat(summary.getTestsFailedCount()).as("failed").isEqualTo(0L);
        softly.assertAll();
    }

    @Test
    void modifiesVariableThenHotSwapsRunningApp(@TempDir Path work) throws Exception {
        assumeTrue(Files.isDirectory(MAIN_CLASSES),
                "Build the sample first: mvn -f samples/sample-maven/pom.xml test-compile");

        try (var app = new AppProcess(MAIN_CLASSES);
             var jdi = attachWithRetry(app.port())) {

            // Baseline: qty=2, unitPrice=100 -> 200. First call also loads the class.
            var baseline = app.iterate();

            // Debugger edit: stop at computePrice entry, set local qty to 5 -> 500.
            jdi.armEntryBreakpoint("demo.PriceService", "computePrice");
            app.tick();
            jdi.resumeSettingIntLocal("qty", 5);
            var debugged = app.nextIter();

            // Hot-swap: recompile PriceService with unitPrice()=999 and redefine it
            // in the live JVM. qty is back to 2 -> 2 * 999 = 1998, and it sticks.
            jdi.redefine("demo.PriceService", priceServiceReturning999(work));
            var hotOne = app.iterate();
            var hotTwo = app.iterate();

            System.err.println("[demo] " + baseline + "   (baseline)");
            System.err.println("[demo] " + debugged + "   (debugger set qty=5)");
            System.err.println("[demo] " + hotOne + "  (hot-swapped unitPrice=999)");
            System.err.println("[demo] " + hotTwo + "  (change persists, no restart)");

            var softly = new SoftAssertions();
            softly.assertThat(baseline).as("baseline").endsWith("price=200");
            softly.assertThat(debugged).as("debugger").endsWith("price=500");
            softly.assertThat(hotOne).as("hotswap").endsWith("price=1998");
            softly.assertThat(hotTwo).as("persists").endsWith("price=1998");
            softly.assertAll();
        }
    }

    private static byte[] priceServiceReturning999(Path work) throws IOException {
        var pkg = Files.createDirectories(work.resolve("demo"));
        var source = pkg.resolve("PriceService.java");
        Files.writeString(source, """
                package demo;
                public class PriceService {
                    public int computePrice(int qty) { return qty * unitPrice(); }
                    public int unitPrice() { return 999; }
                }
                """);
        var result = new EcjCompiler().compile(List.of(source), List.of(), 21);
        var bytecode = result.classFiles().get("demo.PriceService");
        if (bytecode == null) {
            throw new IllegalStateException("No bytecode produced: " + result.diagnostics());
        }
        return bytecode;
    }

    private static JdiHotswap attachWithRetry(int port) throws InterruptedException {
        IllegalStateException last = null;
        for (var attempt = 0; attempt < 50; attempt++) {
            try {
                return JdiHotswap.attach("127.0.0.1", port);
            } catch (IllegalStateException e) {
                last = e;
                Thread.sleep(100);
            }
        }
        throw last;
    }

    /** The sample app launched with JDWP, driven one price computation per stdin line. */
    private static final class AppProcess implements AutoCloseable {

        private final Process process;
        private final int port;
        private final BufferedWriter stdin;
        private final BlockingQueue<String> iterations = new LinkedBlockingQueue<>();

        AppProcess(Path classesDir) throws IOException {
            this.port = freePort();
            var javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            this.process = new ProcessBuilder(
                    javaBin,
                    "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:" + port,
                    "-cp", classesDir.toString(),
                    "demo.App").start();
            this.stdin = new BufferedWriter(
                    new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
            drain(process.getInputStream(), line -> {
                if (line.startsWith("iter=")) {
                    iterations.add(line);
                }
            });
            drain(process.getErrorStream(), line -> { });
        }

        int port() {
            return port;
        }

        void tick() throws IOException {
            stdin.write("\n");
            stdin.flush();
        }

        String nextIter() throws InterruptedException {
            var line = iterations.poll(10, TimeUnit.SECONDS);
            if (line == null) {
                throw new IllegalStateException("Timed out waiting for app output");
            }
            return line;
        }

        String iterate() throws IOException, InterruptedException {
            tick();
            return nextIter();
        }

        private static int freePort() throws IOException {
            try (var probe = new ServerSocket(0)) {
                return probe.getLocalPort();
            }
        }

        private static void drain(InputStream stream, Consumer<String> sink) {
            var reader = new Thread(() -> {
                try (var buffered = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = buffered.readLine()) != null) {
                        sink.accept(line);
                    }
                } catch (IOException ignored) {
                    // Stream closed when the process exits; nothing to do.
                }
            });
            reader.setDaemon(true);
            reader.start();
        }

        @Override
        public void close() {
            try {
                stdin.close();
            } catch (IOException ignored) {
                // Closing stdin ends the app's read loop; ignore late failures.
            }
            process.destroy();
        }
    }
}
