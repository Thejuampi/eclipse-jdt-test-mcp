package com.jdttest.engine.test;

import java.io.IOException;
import java.lang.instrument.ClassDefinition;
import java.lang.instrument.Instrumentation;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One warm test session inside the daemon JVM. Keeps a classloader alive across
 * runs and, when the {@code -javaagent} supplied {@link Instrumentation},
 * redefines changed project classes IN PLACE (Flavor B hotswap) before re-running
 * — no restart, no new loader, JIT-hot code retained.
 *
 * <p>How change is detected without the caller's help: after each run the session
 * snapshots the on-disk bytes of every class the retained loader loaded from a
 * project output dir. Before the next run it re-reads those files; any that
 * differ are redefined. A structural change (new method/field, changed hierarchy)
 * makes {@code redefineClasses} throw, so the session drops the loader and builds
 * a fresh one — always correct, just not hot.
 *
 * <p>Without the agent (no {@code Instrumentation}) a retained loader could never
 * see new bytecode, so the session rebuilds a fresh loader every run — the plain
 * warm-reuse behavior.
 */
final class WarmSession {

    private final URL[] classpath;
    private final List<Path> classDirs;
    private final Instrumentation instrumentation; // null when the agent is absent
    private final Map<String, byte[]> snapshot = new HashMap<>();

    private URLClassLoader loader;

    WarmSession(URL[] classpath) {
        this.classpath = classpath;
        this.classDirs = directoriesOf(classpath);
        this.instrumentation = locateInstrumentation();
    }

    /**
     * Run a test, hot-swapping changed classes first when possible. Returns the
     * runner's {@code JDTTEST-} text plus a trailing {@code JDTTEST-HOTSWAP} line.
     */
    String run(String testClass, String testMethod) throws ReflectiveOperationException {
        var redefined = 0;
        boolean fresh;
        if (loader == null || instrumentation == null) {
            freshLoader();
            fresh = true;
        } else {
            var changed = detectChanged();
            if (changed.isEmpty()) {
                fresh = false; // reuse the loader as-is; nothing to swap
            } else if (tryRedefine(changed)) {
                redefined = changed.size();
                fresh = false;
            } else {
                freshLoader(); // redefine rejected -> fresh loader picks up new bytes
                fresh = true;
            }
        }
        var text = runInLoader(testClass, testMethod);
        snapshotLoaded();
        return text + "JDTTEST-HOTSWAP redefined=" + redefined + " fresh=" + fresh + "\n";
    }

    private boolean tryRedefine(List<ClassDefinition> changed) {
        try {
            instrumentation.redefineClasses(changed.toArray(ClassDefinition[]::new));
            return true;
        } catch (Throwable t) {
            // ClassFormatError / UnsupportedOperationException on a structural change,
            // or any redefine rejection. The fresh-loader fallback handles it.
            return false;
        }
    }

    /** Loaded classes whose on-disk bytes now differ from the last snapshot. */
    private List<ClassDefinition> detectChanged() {
        var changed = new ArrayList<ClassDefinition>();
        for (var type : loadedProjectClasses().entrySet()) {
            var name = type.getKey();
            var previous = snapshot.get(name);
            if (previous == null) {
                continue; // first time we have seen it loaded; snapshot below
            }
            var current = diskBytes(name);
            if (current != null && !Arrays.equals(previous, current)) {
                changed.add(new ClassDefinition(type.getValue(), current));
            }
        }
        return changed;
    }

    private void snapshotLoaded() {
        for (var type : loadedProjectClasses().entrySet()) {
            var bytes = diskBytes(type.getKey());
            if (bytes != null) {
                snapshot.put(type.getKey(), bytes);
            }
        }
    }

    /** Classes loaded by the retained loader that live in a project output dir (redefinable). */
    private Map<String, Class<?>> loadedProjectClasses() {
        var result = new HashMap<String, Class<?>>();
        if (instrumentation == null) {
            return result;
        }
        for (var type : instrumentation.getAllLoadedClasses()) {
            if (type.getClassLoader() == loader && diskBytes(type.getName()) != null) {
                result.put(type.getName(), type);
            }
        }
        return result;
    }

    private byte[] diskBytes(String binaryName) {
        var relative = binaryName.replace('.', '/') + ".class";
        for (var dir : classDirs) {
            var file = dir.resolve(relative);
            if (Files.isRegularFile(file)) {
                try {
                    return Files.readAllBytes(file);
                } catch (IOException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private void freshLoader() {
        closeLoader();
        loader = new URLClassLoader(classpath, ClassLoader.getPlatformClassLoader());
        snapshot.clear();
    }

    private String runInLoader(String testClass, String testMethod) throws ReflectiveOperationException {
        var current = Thread.currentThread();
        var previous = current.getContextClassLoader();
        try {
            current.setContextClassLoader(loader);
            var runner = Class.forName(JUnitRunnerMain.class.getName(), true, loader);
            var run = runner.getMethod("runToText", String.class, String.class);
            return (String) run.invoke(null, testClass, testMethod);
        } finally {
            current.setContextClassLoader(previous);
        }
    }

    private void closeLoader() {
        if (loader != null) {
            try {
                loader.close();
            } catch (IOException ignored) {
                // Old loader is being discarded; its classes GC when unreferenced.
            }
        }
    }

    private static List<Path> directoriesOf(URL[] classpath) {
        var dirs = new ArrayList<Path>();
        for (var url : classpath) {
            try {
                var path = Path.of(url.toURI());
                if (Files.isDirectory(path)) {
                    dirs.add(path);
                }
            } catch (URISyntaxException | IllegalArgumentException ignored) {
                // Non-file URL (e.g. a jar entry); not a redefinable source dir.
            }
        }
        return dirs;
    }

    private static Instrumentation locateInstrumentation() {
        try {
            var agent = Class.forName("com.jdttest.warmagent.WarmAgent");
            return (Instrumentation) agent.getMethod("instrumentation").invoke(null);
        } catch (Throwable t) {
            return null; // agent not attached -> fresh loader per run
        }
    }
}
