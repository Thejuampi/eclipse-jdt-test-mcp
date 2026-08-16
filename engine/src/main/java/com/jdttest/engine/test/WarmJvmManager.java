package com.jdttest.engine.test;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

import org.junit.platform.launcher.core.LauncherFactory;

import com.jdttest.engine.api.TestReport;
import com.jdttest.engine.project.ProjectModel;

/**
 * Owns one warm test JVM ({@link WarmMain}) and talks to it over a socket.
 *
 * <p>The JVM starts once; each {@link #runTest} reuses it, so JVM startup and JIT
 * warmup are paid a single time. The daemon runs every test in a fresh child
 * classloader, so recompiled bytecode is still picked up between runs.
 *
 * <p>We are the socket <em>server</em>: {@link #start} opens an ephemeral port,
 * launches the daemon pointing back at it, and accepts the daemon's connection.
 * That way the daemon needs only a port number on its command line.
 *
 * <p>Not thread-safe — one caller drives one warm JVM. {@link #close} shuts the
 * daemon down and deletes the temp classpath file.
 */
public final class WarmJvmManager implements AutoCloseable {

    private static final Duration DEFAULT_STARTUP = Duration.ofSeconds(30);
    private static final Duration DEFAULT_RUN_TIMEOUT = Duration.ofMinutes(2);

    private final Duration startupTimeout;
    private final Duration runTimeout;

    private Process process;
    private ServerSocket serverSocket;
    private Socket control;
    private BufferedReader in;
    private BufferedWriter out;
    private Path classpathFile;
    private final StringBuilder daemonLog = new StringBuilder();

    public WarmJvmManager() {
        this(DEFAULT_STARTUP, DEFAULT_RUN_TIMEOUT);
    }

    public WarmJvmManager(Duration startupTimeout, Duration runTimeout) {
        this.startupTimeout = startupTimeout;
        this.runTimeout = runTimeout;
    }

    /** Launch the warm JVM for a project and wait until it connects back. */
    public void start(ProjectModel project) {
        if (process != null) {
            throw new IllegalStateException("Warm JVM already started");
        }
        try {
            classpathFile = writeClasspath(project);
            serverSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            serverSocket.setSoTimeout((int) startupTimeout.toMillis());
            process = launch(serverSocket.getLocalPort(), classpathFile);
            drainDaemonOutput();
            acceptControlConnection();
        } catch (IOException e) {
            close();
            throw new UncheckedIOException("Failed to start warm JVM: " + daemonLog, e);
        }
    }

    /** Run one test class (whole class if {@code testMethod} is null/blank) and report. */
    public TestReport runTest(String testClass, String testMethod) {
        if (control == null) {
            throw new IllegalStateException("Warm JVM not started");
        }
        try {
            var command = testMethod == null || testMethod.isBlank()
                    ? "RUN " + testClass
                    : "RUN " + testClass + " " + testMethod;
            out.write(command);
            out.write("\n");
            out.flush();
            return TestReportParser.parse(readUntilEnd());
        } catch (IOException e) {
            throw new UncheckedIOException("Warm JVM run failed for " + testClass, e);
        }
    }

    private String readUntilEnd() throws IOException {
        var deadline = System.nanoTime() + runTimeout.toNanos();
        var body = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
            if (line.equals("JDTTEST-END")) {
                return body.toString();
            }
            body.append(line).append('\n');
            if (System.nanoTime() > deadline) {
                throw new IOException("Warm JVM exceeded run timeout");
            }
        }
        // Daemon closed the connection before ending the result — likely crashed.
        throw new IOException("Warm JVM connection closed mid-run. Daemon output: " + daemonLog);
    }

    private Process launch(int port, Path classpath) throws IOException {
        var command = new ArrayList<String>();
        command.add(Jvms.javaExecutable());
        var agent = agentJar();
        if (agent != null) {
            command.add("-javaagent:" + agent); // enables in-place redefine (Flavor B)
        }
        command.add("-cp");
        command.add(launchClasspath());
        command.add(WarmMain.class.getName());
        command.add(Integer.toString(port));
        command.add(classpath.toString());
        return new ProcessBuilder(command).redirectErrorStream(true).start();
    }

    /**
     * Path to warm-agent.jar, or null if it is not on our classpath as a jar. When
     * null the warm JVM still runs (rebuilding a loader each time) — just no hotswap.
     */
    private static String agentJar() {
        try {
            var agent = Class.forName("com.jdttest.warmagent.WarmAgent");
            var jar = Jvms.codeSourceOf(agent);
            return jar.endsWith(".jar") ? jar : null; // -javaagent needs a jar, not a classes dir
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    /** Classpath the daemon JVM itself needs: our engine classes and the JUnit launcher. */
    private static String launchClasspath() {
        var engine = Jvms.codeSourceOf(WarmMain.class);
        var launcher = Jvms.codeSourceOf(LauncherFactory.class);
        return engine.equals(launcher) ? engine : engine + File.pathSeparator + launcher;
    }

    private void acceptControlConnection() throws IOException {
        control = serverSocket.accept();
        in = new BufferedReader(new InputStreamReader(control.getInputStream(), StandardCharsets.UTF_8));
        out = new BufferedWriter(new OutputStreamWriter(control.getOutputStream(), StandardCharsets.UTF_8));
    }

    /** Copy the daemon's merged stdout/stderr into a buffer, so failures carry diagnostics. */
    private void drainDaemonOutput() {
        var stream = process.getInputStream();
        var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        var thread = new Thread(() -> {
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    synchronized (daemonLog) {
                        daemonLog.append(line).append('\n');
                    }
                }
            } catch (IOException ignored) {
                // Process ended; nothing left to drain.
            }
        }, "warm-jvm-drain");
        thread.setDaemon(true);
        thread.start();
    }

    private static Path writeClasspath(ProjectModel project) throws IOException {
        var joined = new StringBuilder();
        for (var path : project.testClasspath()) {
            if (joined.length() > 0) {
                joined.append(File.pathSeparator);
            }
            joined.append(path);
        }
        var file = Files.createTempFile("jdttest-warm-cp", ".txt");
        Files.writeString(file, joined.toString(), StandardCharsets.UTF_8);
        return file;
    }

    @Override
    public void close() {
        sendShutdown();
        stopProcess();
        closeQuietly(in);
        closeQuietly(out);
        closeQuietly(control);
        closeQuietly(serverSocket);
        deleteClasspathFile();
    }

    private void sendShutdown() {
        if (out == null) {
            return;
        }
        try {
            out.write("SHUTDOWN\n");
            out.flush();
        } catch (IOException ignored) {
            // Already gone; stopProcess still forces it down.
        }
    }

    private void stopProcess() {
        if (process == null) {
            return;
        }
        try {
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        }
    }

    private void deleteClasspathFile() {
        if (classpathFile == null) {
            return;
        }
        try {
            Files.deleteIfExists(classpathFile);
        } catch (IOException ignored) {
            // Temp dir cleanup will get it eventually.
        }
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception ignored) {
            // Best-effort cleanup.
        }
    }
}
