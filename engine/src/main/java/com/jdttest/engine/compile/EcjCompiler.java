package com.jdttest.engine.compile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.ServiceLoader;
import javax.tools.Diagnostic.Kind;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import com.jdttest.engine.api.CompileResult;
import com.jdttest.engine.api.Diagnostic;
import com.jdttest.engine.api.Severity;
import com.jdttest.engine.project.ProjectModel;

/**
 * Compiles Java sources to bytecode with the Eclipse compiler (ECJ) through the
 * JSR-199 {@link JavaCompiler} API. No OSGi or Eclipse workspace runtime is used.
 *
 * <p>ECJ over the JDK's javac because it is fast, error-tolerant (still emits
 * bytecode for the good parts when some sources fail), and produces the same
 * diagnostics an Eclipse-based editor would show.
 *
 * <p>This class returns only UI-agnostic {@code api} types; no {@code javax.tools}
 * or ECJ type leaks through its public surface.
 */
public final class EcjCompiler {

    private final JavaCompiler compiler = locateEclipseCompiler();

    /**
     * Compile {@code sources} against {@code classpath}, targeting the given Java
     * {@code release}. Emitted bytecode is returned in memory.
     *
     * @param classpath dependency jars and prior output dirs to resolve against;
     *                  may be empty (platform classes come from {@code --release})
     */
    public CompileResult compile(List<Path> sources, List<Path> classpath, int release) {
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var standard = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
             var fileManager = new InMemoryFileManager(standard)) {

            var ok = run(standard, fileManager, diagnostics, sources, classpath, release);

            var classFiles = new LinkedHashMap<String, byte[]>();
            fileManager.outputs().forEach((name, file) -> classFiles.put(name, file.toByteArray()));

            return new CompileResult(ok, toApiDiagnostics(diagnostics), classFiles);
        } catch (IOException e) {
            throw new UncheckedIOException("Compiler file manager failed", e);
        }
    }

    /**
     * Compile against the project's test classpath and write each emitted
     * {@code .class} to the project's output dir — main sources to {@code target/classes},
     * test sources to {@code target/test-classes}. This closes the edit loop so
     * {@code run_test} sees the change without any build tool running.
     *
     * <p>Routing is per class, by the source that produced it, so a mixed batch
     * lands correctly. ECJ still emits bytecode for the good parts on error, so
     * whatever compiled is written even when {@code success} is false.
     */
    public CompileResult compileToDisk(List<Path> sources, ProjectModel project, int release) {
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var standard = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
             var fileManager = new InMemoryFileManager(standard)) {

            var ok = run(standard, fileManager, diagnostics, sources, project.testClasspath(), release);

            var classFiles = new LinkedHashMap<String, byte[]>();
            for (var file : fileManager.outputs().values()) {
                var bytes = file.toByteArray();
                write(outputDirFor(file.origin(), project), file.binaryName(), bytes);
                classFiles.put(file.binaryName(), bytes);
            }
            return new CompileResult(ok, toApiDiagnostics(diagnostics), classFiles);
        } catch (IOException e) {
            throw new UncheckedIOException("Compiler file manager failed", e);
        }
    }

    private boolean run(StandardJavaFileManager standard, InMemoryFileManager fileManager,
            DiagnosticCollector<JavaFileObject> diagnostics, List<Path> sources, List<Path> classpath, int release)
            throws IOException {
        standard.setLocationFromPaths(StandardLocation.CLASS_PATH, classpath);
        var units = standard.getJavaFileObjectsFromPaths(sources);
        // -g: full debug info (lines + source + local-variable table). Lines/source
        // give clean stack->file:line; the local-variable table lets JDI hotswap set
        // locals by name (AbsentInformationException without it).
        var options = List.of("--release", Integer.toString(release), "-proc:none", "-g");
        return compiler.getTask(null, fileManager, diagnostics, options, null, units).call();
    }

    private static Path outputDirFor(URI origin, ProjectModel project) {
        if (origin != null && Path.of(origin).startsWith(project.testSourceRoot())) {
            return project.testOutput();
        }
        return project.mainOutput();
    }

    private static void write(Path outputDir, String binaryName, byte[] bytes) throws IOException {
        var target = outputDir.resolve(binaryName.replace('.', '/') + ".class");
        Files.createDirectories(target.getParent());
        Files.write(target, bytes);
    }

    private static List<Diagnostic> toApiDiagnostics(DiagnosticCollector<JavaFileObject> collector) {
        var result = new ArrayList<Diagnostic>();
        for (var d : collector.getDiagnostics()) {
            var source = d.getSource();
            var file = source == null ? null : source.getName();
            result.add(new Diagnostic(
                    file,
                    d.getLineNumber(),
                    d.getColumnNumber(),
                    d.getStartPosition(),
                    d.getEndPosition(),
                    toSeverity(d.getKind()),
                    d.getMessage(Locale.ROOT),
                    d.getCode()));
        }
        return List.copyOf(result);
    }

    private static Severity toSeverity(Kind kind) {
        return switch (kind) {
            case ERROR -> Severity.ERROR;
            case WARNING, MANDATORY_WARNING -> Severity.WARNING;
            default -> Severity.INFO;
        };
    }

    /**
     * Find ECJ's JSR-199 provider via {@link ServiceLoader}. ECJ registers
     * {@code EclipseCompiler} in {@code META-INF/services/javax.tools.JavaCompiler};
     * the JDK's own javac is not registered this way, so this picks ECJ.
     */
    private static JavaCompiler locateEclipseCompiler() {
        for (var candidate : ServiceLoader.load(JavaCompiler.class, EcjCompiler.class.getClassLoader())) {
            if (candidate.getClass().getName().toLowerCase(Locale.ROOT).contains("eclipse")) {
                return candidate;
            }
        }
        throw new IllegalStateException(
                "Eclipse compiler (ECJ) not found on the classpath. Is org.eclipse.jdt:ecj a dependency?");
    }
}
