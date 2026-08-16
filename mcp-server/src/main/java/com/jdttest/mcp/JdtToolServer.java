package com.jdttest.mcp;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.jdttest.engine.api.CompileResult;
import com.jdttest.engine.api.Severity;
import com.jdttest.engine.api.TestReport;
import com.jdttest.engine.compile.DependentsTracker;
import com.jdttest.engine.compile.EcjCompiler;
import com.jdttest.engine.project.MavenClasspathResolver;
import com.jdttest.engine.project.ProjectDiscovery;
import com.jdttest.engine.project.ProjectModel;
import com.jdttest.engine.test.TestRunner;
import com.jdttest.engine.test.WarmJvmManager;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpServerTransportProvider;

/**
 * The MCP adapter over the engine. Maps tools to engine services; leaks no
 * engine or MCP types across the boundary beyond what each side needs.
 *
 * <p>State is a single loaded project (MCP stdio serializes calls per session,
 * so a plain volatile field is enough).
 */
public final class JdtToolServer {

    // Target release is fixed for now; a later phase reads it from the project.
    private static final int RELEASE = 21;

    private final MavenClasspathResolver resolver = new MavenClasspathResolver();
    private final ProjectDiscovery discovery = new ProjectDiscovery();
    private final EcjCompiler compiler = new EcjCompiler();
    private final DependentsTracker dependents = new DependentsTracker();
    private final TestRunner testRunner = new TestRunner();
    private volatile ProjectModel project;
    // Warm test JVM for the loaded project. Started on the first run_test, reused
    // after; dropped when a project loads. Cold TestRunner is the fallback.
    private WarmJvmManager warm;

    public McpSyncServer start(McpServerTransportProvider transport) {
        Runtime.getRuntime().addShutdownHook(new Thread(this::closeWarm, "warm-jvm-shutdown"));
        return McpServer.sync(transport)
                .serverInfo("eclipse-jdt-test-mcp", "0.1.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .toolCall(loadProjectTool(), this::loadProject)
                .toolCall(compileTool(), this::compile)
                .toolCall(runTestTool(), this::runTest)
                .build();
    }

    private static McpSchema.Tool loadProjectTool() {
        return McpSchema.Tool.builder()
                .name("load_project")
                .description("Discover and load the Java project enclosing a path: walk up to the nearest "
                        + "Maven (pom.xml) or Gradle build file, resolve and cache its dependency classpath, "
                        + "and derive source roots. Pass any path INSIDE the project, or omit 'projectDir' to "
                        + "use the server's working directory. Run once before compile. Maven runs only here, "
                        + "and only when pom.xml changes.")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectDir", Map.of(
                                        "type", "string",
                                        "description", "Optional path inside the project (a directory or a source "
                                                + "file). Defaults to the server's working directory.")),
                        "required", List.of()))
                .build();
    }

    private McpSchema.CallToolResult loadProject(McpSyncServerExchange exchange, McpSchema.CallToolRequest request) {
        try {
            var start = optionalStringArg(request, "projectDir");
            var startPath = start == null ? Path.of(System.getProperty("user.dir")) : Path.of(start);
            var discovered = discovery.discover(startPath);
            if (discovered.isEmpty()) {
                return error("No Maven or Gradle project found from " + startPath.toAbsolutePath()
                        + ". Point 'projectDir' inside your project.");
            }
            var found = discovered.get();
            if (found.tool() != ProjectDiscovery.BuildTool.MAVEN) {
                return error("Found a " + found.tool() + " project at " + found.root()
                        + ", but only Maven is wired up so far.");
            }
            var model = resolver.resolve(found.root());
            this.project = model;
            closeWarm(); // a fresh project needs a fresh warm JVM (new classpath)
            var text = "Loaded " + model.root() + " (" + found.tool() + ")"
                    + "\n  dependencies : " + model.dependencyClasspath().size() + " jars"
                    + "\n  main sources : " + model.mainSourceRoot()
                    + "\n  test sources : " + model.testSourceRoot();
            return ok(text);
        } catch (RuntimeException e) {
            return error("load_project failed: " + e.getMessage());
        }
    }

    private static McpSchema.Tool compileTool() {
        return McpSchema.Tool.builder()
                .name("compile")
                .description("Compile the given Java files with ECJ against the loaded project's classpath, "
                        + "write the bytecode to the project's output dir (main to target/classes, test to "
                        + "target/test-classes), and return diagnostics. Fast; no build tool runs. "
                        + "Also recompiles the project files that depend on the changed types, so an "
                        + "incompatible API change surfaces here instead of as a stale-bytecode surprise "
                        + "at run_test. Run before run_test so it sees the change.")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "files", Map.of(
                                        "type", "array",
                                        "items", Map.of("type", "string"),
                                        "description", "Absolute paths of .java files to compile")),
                        "required", List.of("files")))
                .build();
    }

    private McpSchema.CallToolResult compile(McpSyncServerExchange exchange, McpSchema.CallToolRequest request) {
        var model = project;
        if (model == null) {
            return error("No project loaded. Call load_project first.");
        }
        try {
            var files = stringListArg(request, "files").stream().map(Path::of).toList();
            // Recompile dependents too, so an API break surfaces now, not at run_test.
            var toCompile = dependents.expand(files, model);
            var result = compiler.compileToDisk(toCompile, model, RELEASE);
            return ok(renderCompile(result));
        } catch (RuntimeException e) {
            return error("compile failed: " + e.getMessage());
        }
    }

    private static String renderCompile(CompileResult result) {
        var errors = result.diagnostics().stream().filter(d -> d.severity() == Severity.ERROR).count();
        var text = new StringBuilder();
        text.append(result.success() && errors == 0 ? "OK" : "FAILED")
                .append(": ").append(result.diagnostics().size()).append(" diagnostic(s), ")
                .append(errors).append(" error(s)\n");
        for (var d : result.diagnostics()) {
            text.append(d.severity()).append(' ')
                    .append(d.file()).append(':').append(d.line()).append(':').append(d.column())
                    .append(" - ").append(d.message()).append('\n');
        }
        return text.toString().stripTrailing();
    }

    private static McpSchema.Tool runTestTool() {
        return McpSchema.Tool.builder()
                .name("run_test")
                .description("Run one JUnit 5 test class (or a single method) against the loaded "
                        + "project's test classpath, and return pass/fail. Reuses a warm JVM for fast "
                        + "reruns (falls back to a cold JVM if the warm one is unavailable). "
                        + "Compile first so it sees your change.")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "testClass", Map.of(
                                        "type", "string",
                                        "description", "Fully qualified test class, e.g. demo.PriceServiceTest"),
                                "testMethod", Map.of(
                                        "type", "string",
                                        "description", "Optional method name to run just one test")),
                        "required", List.of("testClass")))
                .build();
    }

    private McpSchema.CallToolResult runTest(McpSyncServerExchange exchange, McpSchema.CallToolRequest request) {
        var model = project;
        if (model == null) {
            return error("No project loaded. Call load_project first.");
        }
        try {
            var report = runOn(model, stringArg(request, "testClass"), optionalStringArg(request, "testMethod"));
            var text = renderTest(report);
            return report.success() ? ok(text) : error(text);
        } catch (RuntimeException e) {
            return error("run_test failed: " + e.getMessage());
        }
    }

    /**
     * Run through the warm JVM (starting it on first use). If the warm JVM cannot
     * start or dies mid-run, drop it and fall back to a cold child JVM for this
     * run — a slower but always-correct path.
     */
    private TestReport runOn(ProjectModel model, String testClass, String testMethod) {
        try {
            if (warm == null) {
                var manager = new WarmJvmManager();
                manager.start(model);
                warm = manager;
            }
            System.err.println("[jdt-mcp] warm run: " + testClass);
            return warm.runTest(testClass, testMethod);
        } catch (RuntimeException e) {
            System.err.println("[jdt-mcp] warm JVM unavailable, cold run: " + e.getMessage());
            closeWarm();
            return testRunner.run(model, testClass, testMethod);
        }
    }

    private synchronized void closeWarm() {
        if (warm != null) {
            warm.close();
            warm = null;
        }
    }

    private static String renderTest(TestReport report) {
        var text = new StringBuilder();
        text.append(report.success() ? "PASS" : "FAIL")
                .append(": found=").append(report.found())
                .append(" succeeded=").append(report.succeeded())
                .append(" failed=").append(report.failed())
                .append(" aborted=").append(report.aborted())
                .append(" skipped=").append(report.skipped())
                .append(" (").append(report.timeMs()).append(" ms)");
        if (report.hotSwapped()) {
            text.append(" [hotswap: ").append(report.redefined()).append(" class(es)]");
        }
        for (var failure : report.failures()) {
            text.append('\n').append(failure);
        }
        return text.toString();
    }

    private static String stringArg(McpSchema.CallToolRequest request, String name) {
        if (request.arguments().get(name) instanceof String value && !value.isBlank()) {
            return value;
        }
        throw new IllegalArgumentException("Missing string argument '" + name + "'");
    }

    private static String optionalStringArg(McpSchema.CallToolRequest request, String name) {
        return request.arguments().get(name) instanceof String value && !value.isBlank() ? value : null;
    }

    private static List<String> stringListArg(McpSchema.CallToolRequest request, String name) {
        if (request.arguments().get(name) instanceof List<?> list && !list.isEmpty()) {
            var values = new ArrayList<String>();
            for (var element : list) {
                values.add(String.valueOf(element));
            }
            return values;
        }
        throw new IllegalArgumentException("Missing non-empty array argument '" + name + "'");
    }

    private static McpSchema.CallToolResult ok(String text) {
        return McpSchema.CallToolResult.builder().addTextContent(text).isError(false).build();
    }

    private static McpSchema.CallToolResult error(String text) {
        return McpSchema.CallToolResult.builder().addTextContent(text).isError(true).build();
    }
}
