package com.jdttest.engine.test;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import org.junit.platform.launcher.core.LauncherFactory;

/**
 * A warm, reusable test JVM. The manager launches it once with the engine runner
 * classes and the JUnit launcher on the classpath, then feeds it {@code
 * RUN}/{@code SHUTDOWN} commands over a socket. A {@link WarmSession} carries the
 * per-run logic: it keeps a classloader alive and, when launched with the
 * {@code -javaagent}, redefines changed classes in place (Flavor B hotswap)
 * rather than rebuilding the loader.
 *
 * <p>The JVM startup and JIT warmup are paid once, so second and later runs are
 * fast — and with the agent, edited method bodies swap into the still-hot code.
 *
 * <p>Args: {@code <controlPort> <classpathFile>}. The classpath file holds the
 * project test classpath, {@code File.pathSeparator}-joined (passed as a file to
 * dodge command-line length limits).
 */
public final class WarmMain {

    private static final String END = "JDTTEST-END";

    private WarmMain() {
    }

    public static void main(String[] args) throws Exception {
        var controlPort = Integer.parseInt(args[0]);
        var session = new WarmSession(readClasspath(Path.of(args[1])));

        try (var socket = new Socket("127.0.0.1", controlPort);
             var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             var out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = in.readLine()) != null) {
                if (line.equals("SHUTDOWN")) {
                    break;
                }
                if (line.startsWith("RUN ")) {
                    handleRun(session, line.substring(4).trim(), out);
                }
            }
        }
    }

    private static void handleRun(WarmSession session, String spec, BufferedWriter out) throws Exception {
        var parts = spec.split("\\s+", 2);
        var testClass = parts[0];
        var testMethod = parts.length > 1 ? parts[1] : "";
        String result;
        try {
            result = session.run(testClass, testMethod);
        } catch (ReflectiveOperationException e) {
            result = "JDTTEST-ERROR " + e.getMessage() + "\n";
        }
        out.write(result);
        out.write(END);
        out.write("\n");
        out.flush();
    }

    /** Project test classpath from the file, plus our launcher jar and engine runner classes. */
    private static URL[] readClasspath(Path classpathFile) throws Exception {
        var urls = new ArrayList<URL>();
        var raw = Files.readString(classpathFile, StandardCharsets.UTF_8).strip();
        if (!raw.isEmpty()) {
            for (var entry : raw.split(File.pathSeparator)) {
                if (!entry.isBlank()) {
                    urls.add(Path.of(entry.strip()).toUri().toURL());
                }
            }
        }
        urls.add(LauncherFactory.class.getProtectionDomain().getCodeSource().getLocation());
        urls.add(JUnitRunnerMain.class.getProtectionDomain().getCodeSource().getLocation());
        return urls.toArray(URL[]::new);
    }
}
