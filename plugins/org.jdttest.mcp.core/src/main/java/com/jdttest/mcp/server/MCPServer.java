package com.jdttest.mcp.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.jdttest.mcp.JdtTestMcpPlugin;
import com.jdttest.mcp.coverage.CoverageAgent;
import com.jdttest.mcp.jdt.JdtCompiler;
import com.jdttest.mcp.model.CompilationResult;
import com.jdttest.mcp.model.CoverageData;
import com.jdttest.mcp.model.TestResult;
import com.jdttest.mcp.runner.TestResultStore;
import com.jdttest.mcp.runner.TestRunner;

import org.osgi.framework.BundleContext;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Main MCP server entry point for Eclipse JDT Test Runner.
 *
 * <p>This server exposes tools via stdio (standard input/output) for running
 * Java tests and collecting code coverage using Eclipse JDT and JUnit 5.</p>
 *
 * <p>The server follows the Model Context Protocol (MCP) specification,
 * communicating via JSON-RPC messages over stdin/stdout. It provides tools
 * for:</p>
 *
 * <ul>
 *   <li>{@code run_junit_test} - Run a specific test method</li>
 *   <li>{@code run_junit_class} - Run all tests in a class</li>
 *   <li>{@code get_test_results} - Get last test execution results</li>
 *   <li>{@code get_coverage} - Get code coverage for a class</li>
 *   <li>{@code compile_source} - Compile Java sources with Eclipse JDT</li>
 * </ul>
 *
 * <p>The server can be run as:</p>
 * <ol>
 *   <li>Standalone Java application (main method)</li>
 *   <li>OSGi/Eclipse application (via plugin.xml extension)</li>
 * </ol>
 *
 * @see MCPProtocolHandler
 * @see JdtCompiler
 * @see TestRunner
 */
public class MCPServer {

    /**
     * The protocol handler for MCP messages.
     */
    private final MCPProtocolHandler protocolHandler;

    /**
     * The JDT compiler for source compilation.
     */
    private final JdtCompiler compiler;

    /**
     * The result store for persisting test results.
     */
    private final TestResultStore resultStore;

    /**
     * The test runner for executing JUnit tests.
     */
    private final TestRunner testRunner;

    /**
     * Whether the server is running.
     */
    private final AtomicBoolean running;

    /**
     * The currently loaded project path.
     */
    private volatile String currentProjectPath;

    /**
     * Creates a new MCP server.
     */
    public MCPServer() {
        this.protocolHandler = new MCPProtocolHandler();
        this.compiler = new JdtCompiler();
        this.resultStore = new TestResultStore();
        this.testRunner = new TestRunner(resultStore);
        this.running = new AtomicBoolean(true);
        this.currentProjectPath = null;
    }

    /**
     * Creates a new MCP server with injected dependencies (for testing/OSGi).
     *
     * @param protocolHandler the protocol handler
     * @param compiler the JDT compiler
     * @param resultStore the result store
     * @param testRunner the test runner
     */
    public MCPServer(MCPProtocolHandler protocolHandler, JdtCompiler compiler,
                     TestResultStore resultStore, TestRunner testRunner) {
        this.protocolHandler = protocolHandler;
        this.compiler = compiler;
        this.resultStore = resultStore;
        this.testRunner = testRunner;
        this.running = new AtomicBoolean(true);
        this.currentProjectPath = null;
    }

    /**
     * Main entry point for running the server as a standalone application.
     *
     * @param args command line arguments (not used)
     */
    public static void main(String[] args) {
        MCPServer server = new MCPServer();
        server.run();
    }

    /**
     * Starts the server and runs the main loop.
     *
     * <p>This method reads JSON-RPC messages from stdin and writes
     * responses to stdout. It runs until the server is stopped or
     * stdin is closed.</p>
     */
    public void run() {
        logInfo("Eclipse JDT Test MCP Server starting...");
        logInfo("Listening for MCP protocol messages via stdio");

        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
            String line;
            StringBuilder messageBuffer = new StringBuilder();

            while (running.get()) {
                line = reader.readLine();

                if (line == null) {
                    // stdin closed
                    break;
                }

                if (line.trim().isEmpty()) {
                    continue;
                }

                messageBuffer.append(line);

                // Try to parse the message
                JsonObject message = protocolHandler.parseMessage(messageBuffer.toString());

                if (message != null) {
                    // Successfully parsed, clear buffer and handle
                    messageBuffer = new StringBuilder();
                    handleMessage(message);
                } else {
                    // Message incomplete, keep reading
                    // But clear if it doesn't start with '{'
                    if (!line.trim().startsWith("{")) {
                        messageBuffer = new StringBuilder();
                    }
                }
            }
        } catch (Exception e) {
            logError("Error reading from stdin: " + e.getMessage());
            e.printStackTrace();
        }

        logInfo("Eclipse JDT Test MCP Server shutting down");
    }

    /**
     * Stops the server.
     */
    public void stop() {
        running.set(false);
    }

    /**
     * Handles an incoming MCP protocol message.
     *
     * @param message the parsed JSON-RPC message
     */
    private void handleMessage(JsonObject message) {
        try {
            String method = protocolHandler.getMethod(message);

            if (method == null) {
                sendError(message, MCPProtocolHandler.ErrorCodes.INVALID_REQUEST,
                    "Missing 'method' field");
                return;
            }

            switch (method) {
                case "initialize":
                    handleInitialize(message);
                    break;

                case "tools/list":
                    handleToolsList(message);
                    break;

                case "tools/call":
                    handleToolCall(message);
                    break;

                case "ping":
                    handlePing(message);
                    break;

                case "shutdown":
                    handleShutdown(message);
                    break;

                default:
                    sendError(message, MCPProtocolHandler.ErrorCodes.METHOD_NOT_FOUND,
                        "Unknown method: " + method);
            }

        } catch (Exception e) {
            sendError(message, MCPProtocolHandler.ErrorCodes.INTERNAL_ERROR, e.getMessage());
            logError("Error handling message: " + e.getMessage());
        }
    }

    /**
     * Handles the initialize request.
     */
    private void handleInitialize(JsonObject message) {
        JsonObject result = new JsonObject();
        result.addProperty("protocolVersion", "2024-11-05");
        result.addProperty("name", "eclipse-jdt-test-mcp");
        result.addProperty("version", "1.0.0");

        JsonObject capabilities = new JsonObject();
        capabilities.addProperty("tools", true);

        JsonObject serverInfo = new JsonObject();
        serverInfo.addProperty("name", "Eclipse JDT Test MCP Server");
        serverInfo.addProperty("version", "1.0.0");
        result.add("serverInfo", serverInfo);

        result.add("capabilities", capabilities);

        sendResponse(message, result);
    }

    /**
     * Handles the tools/list request.
     */
    private void handleToolsList(JsonObject message) {
        JsonObject toolsList = new JsonObject();
        toolsList.add("tools", getToolsDefinition());
        sendResponse(message, toolsList);
    }

    /**
     * Handles the tools/call request.
     */
    private void handleToolCall(JsonObject message) {
        String toolName = protocolHandler.getToolName(message);

        if (toolName == null) {
            sendError(message, MCPProtocolHandler.ErrorCodes.INVALID_PARAMS,
                "Missing tool name");
            return;
        }

        JsonObject arguments = protocolHandler.getToolArguments(message);
        if (arguments == null) {
            arguments = new JsonObject();
        }

        try {
            JsonObject result = executeTool(toolName, arguments);
            sendResponse(message, result);

        } catch (Exception e) {
            sendError(message, MCPProtocolHandler.ErrorCodes.INTERNAL_ERROR,
                "Tool execution error: " + e.getMessage());
            logError("Error executing tool " + toolName + ": " + e.getMessage());
        }
    }

    /**
     * Executes a specific tool.
     */
    private JsonObject executeTool(String toolName, JsonObject arguments) {
        JsonObject result = new JsonObject();

        switch (toolName) {
            case "load_project": {
                String projectPath = arguments.has("path") ?
                    arguments.get("path").getAsString() : null;

                if (projectPath == null) {
                    throw new IllegalArgumentException("path is required");
                }

                this.currentProjectPath = projectPath;
                result.addProperty("success", true);
                result.addProperty("message", "Project loaded: " + projectPath);
                break;
            }

            case "unload_project": {
                String unloadedPath = this.currentProjectPath;
                this.currentProjectPath = null;
                result.addProperty("success", true);
                result.addProperty("message", "Project unloaded: " + (unloadedPath != null ? unloadedPath : "(no project was loaded)"));
                break;
            }

            case "run_test": {
                String className = arguments.has("className") ?
                    arguments.get("className").getAsString() : null;
                String methodName = arguments.has("methodName") ?
                    arguments.get("methodName").getAsString() : null;
                boolean withCoverage = arguments.has("coverage") &&
                    arguments.get("coverage").getAsBoolean();

                if (className == null || methodName == null) {
                    throw new IllegalArgumentException("className and methodName are required");
                }

                TestResult.TestResultsSummary summary = testRunner.runTest(className, methodName, withCoverage);
                result.addProperty("success", true);
                result.addProperty("data", summary.toJson());
                break;
            }

            case "run_tests": {
                String className = arguments.has("className") ?
                    arguments.get("className").getAsString() : null;
                boolean withCoverage = arguments.has("coverage") &&
                    arguments.get("coverage").getAsBoolean();

                TestResult.TestResultsSummary summary;
                if (className != null) {
                    // Run specific class
                    summary = testRunner.runClass(className, withCoverage);
                } else {
                    // Run all tests in loaded project
                    if (currentProjectPath == null) {
                        throw new IllegalArgumentException("No project loaded. Use load_project first.");
                    }
                    summary = testRunner.runAllTests(currentProjectPath);
                }

                result.addProperty("success", true);
                result.addProperty("data", summary.toJson());
                break;
            }

            case "run_all_tests": {
                if (currentProjectPath == null) {
                    throw new IllegalArgumentException("No project loaded. Use load_project first.");
                }

                boolean withCoverage = arguments.has("coverage") &&
                    arguments.get("coverage").getAsBoolean();

                TestResult.TestResultsSummary summary = testRunner.runAllTests(currentProjectPath);
                result.addProperty("success", true);
                result.addProperty("data", summary.toJson());
                break;
            }

            case "run_test_pattern": {
                if (currentProjectPath == null) {
                    throw new IllegalArgumentException("No project loaded. Use load_project first.");
                }

                String pattern = arguments.has("pattern") ?
                    arguments.get("pattern").getAsString() : null;
                boolean withCoverage = arguments.has("coverage") &&
                    arguments.get("coverage").getAsBoolean();

                if (pattern == null) {
                    throw new IllegalArgumentException("pattern is required");
                }

                TestResult.TestResultsSummary summary = testRunner.runTestPattern(pattern, withCoverage);
                result.addProperty("success", true);
                result.addProperty("data", summary.toJson());
                break;
            }

            case "list_tests": {
                if (currentProjectPath == null) {
                    throw new IllegalArgumentException("No project loaded. Use load_project first.");
                }

                com.google.gson.JsonArray tests = testRunner.listTests(currentProjectPath);
                result.addProperty("success", true);
                result.add("data", tests);
                break;
            }

            case "get_test_class_info": {
                String className = arguments.has("className") ?
                    arguments.get("className").getAsString() : null;

                if (className == null) {
                    throw new IllegalArgumentException("className is required");
                }

                String classInfo = testRunner.getTestClassInfo(className);
                result.addProperty("success", true);
                result.addProperty("data", classInfo);
                break;
            }

            case "compile_project": {
                if (currentProjectPath == null) {
                    throw new IllegalArgumentException("No project loaded. Use load_project first.");
                }

                List<String> classpath = new ArrayList<>();
                if (arguments.has("classpath") && arguments.get("classpath").isJsonArray()) {
                    arguments.getAsJsonArray("classpath").forEach(elem -> {
                        classpath.add(elem.getAsString());
                    });
                }

                CompilationResult compilationResult = compiler.compile(currentProjectPath, classpath);
                result.addProperty("success", true);
                result.addProperty("data", compilationResult.toJson());
                break;
            }

            case "compile_source": {
                String sourcePath = arguments.has("sourcePath") ?
                    arguments.get("sourcePath").getAsString() : null;

                List<String> classpath = new ArrayList<>();
                if (arguments.has("classpath") && arguments.get("classpath").isJsonArray()) {
                    arguments.getAsJsonArray("classpath").forEach(elem -> {
                        classpath.add(elem.getAsString());
                    });
                }

                if (sourcePath == null) {
                    throw new IllegalArgumentException("sourcePath is required");
                }

                CompilationResult compilationResult = compiler.compile(sourcePath, classpath);
                result.addProperty("success", true);
                result.addProperty("data", compilationResult.toJson());
                break;
            }

            case "get_test_results": {
                TestResult.TestResultsSummary summary = resultStore.getLastResults();
                if (summary != null) {
                    result.addProperty("success", true);
                    result.addProperty("data", summary.toJson());
                } else {
                    result.addProperty("success", true);
                    result.addProperty("data", "{\"message\":\"No test results available\"}");
                }
                break;
            }

            case "get_coverage": {
                String className = arguments.has("className") ?
                    arguments.get("className").getAsString() : null;

                if (className == null) {
                    throw new IllegalArgumentException("className is required");
                }

                CoverageData coverage = new CoverageData();
                coverage.setClassName(className);
                result.addProperty("success", true);
                result.addProperty("data", coverage.toJson());
                break;
            }

            default:
                throw new IllegalArgumentException("Unknown tool: " + toolName);
        }

        return result;
    }

    /**
     * Handles the ping request.
     */
    private void handlePing(JsonObject message) {
        JsonObject result = new JsonObject();
        result.addProperty("message", "pong");
        sendResponse(message, result);
    }

    /**
     * Handles the shutdown request.
     */
    private void handleShutdown(JsonObject message) {
        JsonObject result = new JsonObject();
        result.addProperty("message", "Shutting down");
        sendResponse(message, result);
        stop();
    }

    /**
     * Gets the tools definition for tools/list.
     */
    JsonObject getToolsDefinition() {
        JsonObject tools = new JsonObject();

        // load_project tool - Load a project for subsequent operations
        JsonObject loadProject = new JsonObject();
        loadProject.addProperty("name", "load_project");
        loadProject.addProperty("description", "Load a Java project for testing. Must be called before other project operations.");
        JsonObject loadProjectInput = new JsonObject();
        loadProjectInput.addProperty("type", "object");
        JsonObject loadProjectProps = new JsonObject();
        addStringProperty(loadProjectProps, "path", "Path to the project root");
        loadProjectInput.add("properties", loadProjectProps);
        loadProjectInput.add("required", createJsonArray(List.of("path")));
        loadProject.add("inputSchema", loadProjectInput);
        tools.add("load_project", loadProject);

        // unload_project tool - Release project resources
        JsonObject unloadProject = new JsonObject();
        unloadProject.addProperty("name", "unload_project");
        unloadProject.addProperty("description", "Unload the current project and release resources");
        JsonObject unloadProjectInput = new JsonObject();
        unloadProjectInput.addProperty("type", "object");
        unloadProject.add("inputSchema", unloadProjectInput);
        tools.add("unload_project", unloadProject);

        // run_test tool (generic, framework-agnostic)
        JsonObject runTest = new JsonObject();
        runTest.addProperty("name", "run_test");
        runTest.addProperty("description", "Run a specific test method");
        JsonObject runTestInput = new JsonObject();
        runTestInput.addProperty("type", "object");
        JsonObject runTestProps = new JsonObject();
        addStringProperty(runTestProps, "className", "Fully qualified class name of the test");
        addStringProperty(runTestProps, "methodName", "Name of the test method to run");
        addBooleanProperty(runTestProps, "coverage", "Whether to collect code coverage", false);
        runTestInput.add("properties", runTestProps);
        runTestInput.add("required", createJsonArray(List.of("className", "methodName")));
        runTest.add("inputSchema", runTestInput);
        tools.add("run_test", runTest);

        // run_tests tool - Run specific class or all tests in loaded project
        JsonObject runClass = new JsonObject();
        runClass.addProperty("name", "run_tests");
        runClass.addProperty("description", "Run tests - either a specific class or all tests in the loaded project");
        JsonObject runClassInput = new JsonObject();
        runClassInput.addProperty("type", "object");
        JsonObject runClassProps = new JsonObject();
        addStringProperty(runClassProps, "className", "Fully qualified class name (optional - if not provided, runs all tests)");
        addBooleanProperty(runClassProps, "coverage", "Whether to collect code coverage", false);
        runClassInput.add("properties", runClassProps);
        runClass.add("inputSchema", runClassInput);
        tools.add("run_tests", runClass);

        // run_all_tests tool - Run all tests in loaded project
        JsonObject runAllTests = new JsonObject();
        runAllTests.addProperty("name", "run_all_tests");
        runAllTests.addProperty("description", "Run ALL tests in the loaded project");
        JsonObject runAllTestsInput = new JsonObject();
        runAllTestsInput.addProperty("type", "object");
        JsonObject runAllTestsProps = new JsonObject();
        addBooleanProperty(runAllTestsProps, "coverage", "Whether to collect code coverage", false);
        runAllTestsInput.add("properties", runAllTestsProps);
        runAllTests.add("inputSchema", runAllTestsInput);
        tools.add("run_all_tests", runAllTests);

        // run_test_pattern tool - Run tests matching a pattern
        JsonObject runPattern = new JsonObject();
        runPattern.addProperty("name", "run_test_pattern");
        runPattern.addProperty("description", "Run tests matching a name/regex pattern in the loaded project");
        JsonObject runPatternInput = new JsonObject();
        runPatternInput.addProperty("type", "object");
        JsonObject runPatternProps = new JsonObject();
        addStringProperty(runPatternProps, "pattern", "Name pattern (supports wildcards: * and ?)");
        addBooleanProperty(runPatternProps, "coverage", "Whether to collect code coverage", false);
        runPatternInput.add("properties", runPatternProps);
        runPatternInput.add("required", createJsonArray(List.of("pattern")));
        runPattern.add("inputSchema", runPatternInput);
        tools.add("run_test_pattern", runPattern);

        // list_tests tool - List tests in loaded project
        JsonObject listTests = new JsonObject();
        listTests.addProperty("name", "list_tests");
        listTests.addProperty("description", "List all discovered test classes and methods in the loaded project");
        JsonObject listTestsInput = new JsonObject();
        listTestsInput.addProperty("type", "object");
        listTests.add("inputSchema", listTestsInput);
        tools.add("list_tests", listTests);

        // get_test_class_info tool - Get metadata about a test class
        JsonObject getClassInfo = new JsonObject();
        getClassInfo.addProperty("name", "get_test_class_info");
        getClassInfo.addProperty("description", "Get metadata about a test class");
        JsonObject getClassInfoInput = new JsonObject();
        getClassInfoInput.addProperty("type", "object");
        JsonObject getClassInfoProps = new JsonObject();
        addStringProperty(getClassInfoProps, "className", "Fully qualified class name (required)");
        getClassInfoInput.add("properties", getClassInfoProps);
        getClassInfoInput.add("required", createJsonArray(List.of("className")));
        getClassInfo.add("inputSchema", getClassInfoInput);
        tools.add("get_test_class_info", getClassInfo);

        // compile_project tool - Compile the loaded project
        JsonObject compileProject = new JsonObject();
        compileProject.addProperty("name", "compile_project");
        compileProject.addProperty("description", "Compile the loaded Java project");
        JsonObject compileProjectInput = new JsonObject();
        compileProjectInput.addProperty("type", "object");
        JsonObject compileProjectProps = new JsonObject();
        addArrayProperty(compileProjectProps, "classpath", "Additional classpath entries");
        compileProjectInput.add("properties", compileProjectProps);
        compileProject.add("inputSchema", compileProjectInput);
        tools.add("compile_project", compileProject);

        // get_test_results tool
        JsonObject getResults = new JsonObject();
        getResults.addProperty("name", "get_test_results");
        getResults.addProperty("description", "Get results of the last test run");
        JsonObject getResultsInput = new JsonObject();
        getResultsInput.addProperty("type", "object");
        getResults.add("inputSchema", getResultsInput);
        tools.add("get_test_results", getResults);

        // get_coverage tool
        JsonObject getCoverage = new JsonObject();
        getCoverage.addProperty("name", "get_coverage");
        getCoverage.addProperty("description", "Get code coverage for a class");
        JsonObject getCoverageInput = new JsonObject();
        getCoverageInput.addProperty("type", "object");
        JsonObject getCoverageProps = new JsonObject();
        addStringProperty(getCoverageProps, "className", "Fully qualified class name to get coverage for");
        getCoverageInput.add("properties", getCoverageProps);
        getCoverageInput.add("required", createJsonArray(List.of("className")));
        getCoverage.add("inputSchema", getCoverageInput);
        tools.add("get_coverage", getCoverage);

        // compile_source tool
        JsonObject compileSource = new JsonObject();
        compileSource.addProperty("name", "compile_source");
        compileSource.addProperty("description", "Compile Java source files using Eclipse JDT");
        JsonObject compileInput = new JsonObject();
        compileInput.addProperty("type", "object");
        JsonObject compileProps = new JsonObject();
        addStringProperty(compileProps, "sourcePath", "Path to the Java source file or directory");
        addArrayProperty(compileProps, "classpath", "Classpath entries for compilation");
        compileInput.add("properties", compileProps);
        compileInput.add("required", createJsonArray(List.of("sourcePath")));
        compileSource.add("inputSchema", compileInput);
        tools.add("compile_source", compileSource);

        return tools;
    }

    /**
     * Sends a successful response.
     */
    private void sendResponse(JsonObject request, JsonObject result) {
        String response = protocolHandler.formatSuccessResponse(request, result);
        System.out.println(response);
        System.out.flush();
    }

    /**
     * Sends an error response.
     */
    private void sendError(JsonObject request, int code, String message) {
        String response = protocolHandler.formatErrorResponse(request, code, message, null);
        System.out.println(response);
        System.out.flush();
    }

    /**
     * Logs an informational message to stderr.
     */
    private void logInfo(String message) {
        System.err.println("[INFO] MCPServer: " + message);
        System.err.flush();
    }

    /**
     * Logs an error message to stderr.
     */
    private void logError(String message) {
        System.err.println("[ERROR] MCPServer: " + message);
        System.err.flush();
    }

    // Helper methods for JSON construction

    private void addStringProperty(JsonObject props, String name, String description) {
        JsonObject prop = new JsonObject();
        prop.addProperty("type", "string");
        prop.addProperty("description", description);
        props.add(name, prop);
    }

    private void addBooleanProperty(JsonObject props, String name, String description, boolean defaultValue) {
        JsonObject prop = new JsonObject();
        prop.addProperty("type", "boolean");
        prop.addProperty("description", description);
        prop.addProperty("default", defaultValue);
        props.add(name, prop);
    }

    private void addArrayProperty(JsonObject props, String name, String description) {
        JsonObject prop = new JsonObject();
        prop.addProperty("type", "array");
        prop.addProperty("description", description);
        JsonObject items = new JsonObject();
        items.addProperty("type", "string");
        prop.add("items", items);
        props.add(name, prop);
    }

    private com.google.gson.JsonArray createJsonArray(List<String> items) {
        com.google.gson.JsonArray array = new com.google.gson.JsonArray();
        items.forEach(array::add);
        return array;
    }
}
