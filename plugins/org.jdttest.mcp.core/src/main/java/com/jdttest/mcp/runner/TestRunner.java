package com.jdttest.mcp.runner;

import com.jdttest.mcp.coverage.CoverageAgent;
import com.jdttest.mcp.jdt.JdtCompiler;
import com.jdttest.mcp.model.TestResult;
import com.jdttest.mcp.model.TestResult.TestResultsSummary;

import org.junit.platform.engine.DiscoverySelector;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.TestExecutionSummary;

import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runs JUnit tests programmatically using JUnit Platform Launcher.
 *
 * <p>This class provides fast test execution with optional code coverage
 * collection via JaCoCo. It supports two modes:</p>
 *
 * <ul>
 *   <li><b>Fast mode (no coverage):</b> Tests run without coverage instrumentation
 *       for maximum speed</li>
 *   <li><b>Coverage mode:</b> Tests run with JaCoCo coverage collection enabled</li>
 * </ul>
 *
 * <p>Key features:</p>
 * <ul>
 *   <li>Run individual test methods</li>
 *   <li>Run entire test classes</li>
 *   <li>Optional JaCoCo coverage collection</li>
 *   <li>Detailed test result tracking</li>
 *   <li>Result storage for MCP tool access</li>
 * </ul>
 *
 * <p>Usage:</p>
 * <pre>{@code
 * TestRunner runner = new TestRunner(resultStore);
 *
 * // Run without coverage (fast)
 * TestResultsSummary results = runner.runTest("com.example.MyTest", "testMethod", false);
 *
 * // Run with coverage
 * TestResultsSummary results = runner.runClass("com.example.MyTest", true);
 *
 * // Get last results
 * TestResultsSummary last = resultStore.getLastResults();
 * }</pre>
 *
 * @see TestResultStore
 * @see CoverageAgent
 * @see org.junit.platform.launcher.Launcher
 */
public class TestRunner {

    /**
     * The JDT compiler for compiling sources before test execution.
     */
    private final JdtCompiler compiler;

    /**
     * The optional coverage agent for JaCoCo integration.
     */
    private volatile CoverageAgent coverageAgent;

    /**
     * The result store for persisting test results.
     */
    private final TestResultStore resultStore;

    /**
     * Track test start times for duration calculation.
     */
    private final ConcurrentHashMap<String, Long> testStartTimes;

    /**
     * Creates a new TestRunner with the given result store.
     *
     * @param resultStore the result store for persisting test results
     */
    public TestRunner(TestResultStore resultStore) {
        this.compiler = new JdtCompiler();
        this.resultStore = resultStore;
        this.testStartTimes = new ConcurrentHashMap<>();
        // Coverage agent is created lazily when needed
    }

    /**
     * Returns the coverage agent, creating it if necessary.
     *
     * @return the coverage agent
     */
    private CoverageAgent getCoverageAgent() {
        if (coverageAgent == null) {
            synchronized (this) {
                if (coverageAgent == null) {
                    coverageAgent = new CoverageAgent();
                }
            }
        }
        return coverageAgent;
    }

    /**
     * Runs a specific test method.
     *
     * @param className the fully qualified test class name
     * @param methodName the test method name
     * @param withCoverage whether to collect code coverage
     * @return the test execution results summary
     */
    public TestResultsSummary runTest(String className, String methodName, boolean withCoverage) {
        TestResultsSummary summary = new TestResultsSummary();
        summary.setClassName(className);
        summary.setCoverageEnabled(withCoverage);

        long startTime = System.currentTimeMillis();

        try {
            if (withCoverage) {
                // Run with coverage
                CoverageAgent.CoverageExecutionResult coverageResult = getCoverageAgent().executeWithCoverage(() -> {
                    executeSingleTest(className, methodName, summary);
                });

                // Coverage data would be attached to summary here
                // summary.setCoverageData(coverageResult.getCoverage());

            } else {
                // Run without coverage (fast mode)
                executeSingleTest(className, methodName, summary);
            }

        } catch (Exception e) {
            handleExecutionError(className, methodName, e, summary);
        } finally {
            summary.setDurationMs(System.currentTimeMillis() - startTime);
            resultStore.store(summary);
        }

        return summary;
    }

    /**
     * Runs all tests in a test class.
     *
     * @param className the fully qualified test class name
     * @param withCoverage whether to collect code coverage
     * @return the test execution results summary
     */
    public TestResultsSummary runClass(String className, boolean withCoverage) {
        TestResultsSummary summary = new TestResultsSummary();
        summary.setClassName(className);
        summary.setCoverageEnabled(withCoverage);

        long startTime = System.currentTimeMillis();

        try {
            if (withCoverage) {
                // Run with coverage
                CoverageAgent.CoverageExecutionResult coverageResult = getCoverageAgent().executeWithCoverage(() -> {
                    executeTestClass(className, summary);
                });

                // Coverage data would be attached to summary here
                // summary.setCoverageData(coverageResult.getCoverage());

            } else {
                // Run without coverage (fast mode)
                executeTestClass(className, summary);
            }

        } catch (Exception e) {
            handleExecutionError(className, "<class>", e, summary);
        } finally {
            summary.setDurationMs(System.currentTimeMillis() - startTime);
            resultStore.store(summary);
        }

        return summary;
    }

    /**
     * Executes a single test method using JUnit Platform Launcher.
     */
    private void executeSingleTest(String className, String methodName, TestResultsSummary summary) {
        try {
            DiscoverySelector selector = DiscoverySelectors.selectMethod(className, methodName);
            LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(selector)
                .build();

            executeRequest(request, summary);

        } catch (Exception e) {
            handleExecutionError(className, methodName, e, summary);
        }
    }

    /**
     * Executes all tests in a class using JUnit Platform Launcher.
     */
    private void executeTestClass(String className, TestResultsSummary summary) {
        try {
            DiscoverySelector selector = DiscoverySelectors.selectClass(className);
            LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(selector)
                .build();

            executeRequest(request, summary);

        } catch (Exception e) {
            handleExecutionError(className, "<class>", e, summary);
        }
    }

    /**
     * Executes a JUnit Launcher discovery request.
     */
    private void executeRequest(LauncherDiscoveryRequest request, TestResultsSummary summary) {
        Launcher launcher = LauncherFactory.create();
        TestExecutionListener listener = new TestExecutionListener(summary);

        launcher.registerTestExecutionListeners(listener);
        launcher.execute(request);

        summary.finish();
    }

    /**
     * Handles an execution error by adding an error result to the summary.
     */
    private void handleExecutionError(String className, String methodName, Throwable e, TestResultsSummary summary) {
        TestResult error = new TestResult(className, methodName, "FAILED");
        error.setMessage("Failed to run test: " + e.getMessage());
        error.setStackTrace(getStackTrace(e));
        summary.addResult(error);
    }

    /**
     * Gets a stack trace as a string.
     */
    private String getStackTrace(Throwable t) {
        if (t == null) return null;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        t.printStackTrace(new PrintWriter(baos, true));
        return baos.toString();
    }

    /**
     * Clears the JaCoCo execution data.
     */
    public void resetCoverage() {
        if (coverageAgent != null) {
            coverageAgent.reset();
        }
    }

    /**
     * Runs all tests in the project.
     *
     * @param projectPath the path to the project root
     @return the test execution results summary
     */
    public TestResultsSummary runAllTests() {
        return runAllTests("G:/dev/repos/memris");
    }

    /**
     * Runs all tests in the project.
     *
     * @param projectPath the path to the project root
     * @return the test execution results summary
     */
    public TestResultsSummary runAllTests(String projectPath) {
        TestResultsSummary summary = new TestResultsSummary();
        summary.setClassName("<all>");
        summary.setCoverageEnabled(false);

        long startTime = System.currentTimeMillis();

        try {
            // Discover all tests in the project
            LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(DiscoverySelectors.selectPackage(""))
                .build();

            Launcher launcher = LauncherFactory.create();
            TestExecutionListener listener = new TestExecutionListener(summary);

            launcher.registerTestExecutionListeners(listener);
            launcher.execute(request);

            summary.finish();

        } catch (Exception e) {
            handleExecutionError(projectPath, "<all>", e, summary);
        } finally {
            summary.setDurationMs(System.currentTimeMillis() - startTime);
            resultStore.store(summary);
        }

        return summary;
    }

    /**
     * Runs tests matching a pattern.
     *
     * @param pattern the name pattern (supports * and ? wildcards)
     * @param withCoverage whether to collect coverage
     * @return the test execution results summary
     */
    public TestResultsSummary runTestPattern(String pattern, boolean withCoverage) {
        TestResultsSummary summary = new TestResultsSummary();
        summary.setClassName("<pattern:" + pattern + ">");
        summary.setCoverageEnabled(withCoverage);

        long startTime = System.currentTimeMillis();

        try {
            // Use package name pattern matching
            LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(DiscoverySelectors.selectPackage(pattern.replace("*", "")))
                .build();

            Launcher launcher = LauncherFactory.create();
            TestExecutionListener listener = new TestExecutionListener(summary);

            launcher.registerTestExecutionListeners(listener);
            launcher.execute(request);

            summary.finish();

        } catch (Exception e) {
            handleExecutionError(pattern, "<pattern>", e, summary);
        } finally {
            summary.setDurationMs(System.currentTimeMillis() - startTime);
            resultStore.store(summary);
        }

        return summary;
    }

    /**
     * Lists all discovered test classes and methods.
     *
     * @param projectPath the path to the project root
     * @return JSON array of discovered tests
     */
    public com.google.gson.JsonArray listTests(String projectPath) {
        com.google.gson.JsonArray testsArray = new com.google.gson.JsonArray();

        try {
            // Discover all tests using reflection on classpath
            // This is a simplified approach that scans for @Test annotated classes
            java.io.File projectDir = new java.io.File(projectPath);
            java.io.File testDir = new java.io.File(projectDir, "src/test/java");

            if (!testDir.exists()) {
                testDir = new java.io.File(projectDir, "src/main/java");
            }

            if (testDir.exists()) {
                scanForTests(testDir, testDir.getPath().length(), testsArray);
            }

        } catch (Exception e) {
            // Return empty array on error
        }

        return testsArray;
    }

    /**
     * Scans directory for test files.
     */
    private void scanForTests(java.io.File dir, int basePathLength, com.google.gson.JsonArray testsArray) {
        java.io.File[] files = dir.listFiles();
        if (files == null) return;

        for (java.io.File file : files) {
            if (file.isDirectory()) {
                scanForTests(file, basePathLength, testsArray);
            } else if (file.getName().endsWith(".java")) {
                // Extract class name from file path
                String filePath = file.getPath();
                String classPath = filePath.substring(basePathLength + 1)
                    .replace(java.io.File.separatorChar, '.')
                    .replace(".java", "");

                com.google.gson.JsonObject testInfo = new com.google.gson.JsonObject();
                testInfo.addProperty("className", classPath);
                testInfo.addProperty("type", "testClass");
                testsArray.add(testInfo);
            }
        }
    }

    /**
     * Gets metadata about a test class.
     *
     * @param className the fully qualified class name
     * @return JSON string with class metadata
     */
    public String getTestClassInfo(String className) {
        com.google.gson.Gson gson = new com.google.gson.Gson();

        try {
            // Try to load the class to inspect it
            Class<?> clazz = Class.forName(className);

            com.google.gson.JsonObject info = new com.google.gson.JsonObject();
            info.addProperty("className", className);
            info.addProperty("simpleName", clazz.getSimpleName());
            info.addProperty("packageName", clazz.getPackage() != null ? clazz.getPackage().getName() : "");

            // Count test methods
            int testMethodCount = 0;
            com.google.gson.JsonArray testMethods = new com.google.gson.JsonArray();
            com.google.gson.JsonArray annotations = new com.google.gson.JsonArray();

            for (java.lang.reflect.Method method : clazz.getDeclaredMethods()) {
                // Check for JUnit/TestNG annotations
                boolean isTest = false;
                com.google.gson.JsonArray methodAnnotations = new com.google.gson.JsonArray();

                for (java.lang.annotation.Annotation ann : method.getDeclaredAnnotations()) {
                    String annName = ann.annotationType().getSimpleName();
                    if (annName.contains("Test") || annName.contains("Setup") || annName.contains("Before") || annName.contains("After")) {
                        isTest = true;
                        methodAnnotations.add(annName);
                    }
                }

                if (isTest || method.getName().startsWith("test")) {
                    testMethodCount++;
                    com.google.gson.JsonObject methodInfo = new com.google.gson.JsonObject();
                    methodInfo.addProperty("name", method.getName());
                    methodInfo.addProperty("parameters", method.getParameterCount());
                    methodInfo.add("annotations", methodAnnotations);
                    testMethods.add(methodInfo);
                }
            }

            info.addProperty("testMethodCount", testMethodCount);
            info.add("testMethods", testMethods);
            info.addProperty("hasTests", testMethodCount > 0);

            return gson.toJson(info);

        } catch (ClassNotFoundException e) {
            com.google.gson.JsonObject error = new com.google.gson.JsonObject();
            error.addProperty("error", "Class not found: " + className);
            return gson.toJson(error);
        }
    }

    /**
     * Custom test execution listener to collect results.
     */
    private class TestExecutionListener implements org.junit.platform.launcher.TestExecutionListener {
        private final TestResultsSummary summary;

        public TestExecutionListener(TestResultsSummary summary) {
            this.summary = summary;
        }

        public void executionStarted(TestDescriptor testDescriptor) {
            if (testDescriptor.getType().isTest()) {
                String uniqueId = testDescriptor.getUniqueId().toString();
                testStartTimes.put(uniqueId, System.currentTimeMillis());
            }
        }

        public void executionFinished(TestDescriptor testDescriptor,
                                     TestExecutionResult testExecutionResult) {
            if (testDescriptor.getType().isTest()) {
                String uniqueId = testDescriptor.getUniqueId().toString();
                Long startTime = testStartTimes.remove(uniqueId);

                // Get the class and method names from the test descriptor
                String className = getClassName(testDescriptor);
                String methodName = getMethodName(testDescriptor);
                String status = "PASSED";
                String message = null;
                String stackTrace = null;

                if (testExecutionResult.getStatus() == TestExecutionResult.Status.FAILED) {
                    status = "FAILED";
                    Throwable throwable = testExecutionResult.getThrowable().orElse(null);
                    if (throwable != null) {
                        message = throwable.getMessage();
                        stackTrace = getStackTrace(throwable);
                    }
                } else if (testExecutionResult.getStatus() == TestExecutionResult.Status.ABORTED) {
                    status = "SKIPPED";
                }

                TestResult result = new TestResult(className, methodName, status);
                result.setMessage(message);
                result.setStackTrace(stackTrace);

                if (startTime != null) {
                    result.setDurationMs(System.currentTimeMillis() - startTime);
                }

                summary.addResult(result);
            }
        }

        private String getClassName(TestDescriptor descriptor) {
            // Get class name from the display name or unique ID
            String displayName = descriptor.getDisplayName();
            // For method tests, the display name is usually "methodName()"
            // We need to get the class name from the parent or unique ID
            String uniqueId = descriptor.getUniqueId().toString();
            // Extract class name from unique ID format like "[engine:junit-jupiter]/[class:MyClass]/[method:myMethod]"
            int classIndex = uniqueId.indexOf("[class:");
            if (classIndex > 0) {
                int endClassIndex = uniqueId.indexOf("]", classIndex);
                if (endClassIndex > 0) {
                    return uniqueId.substring(classIndex + 7, endClassIndex);
                }
            }
            return displayName;
        }

        private String getMethodName(TestDescriptor descriptor) {
            // Get method name from unique ID
            String uniqueId = descriptor.getUniqueId().toString();
            int methodIndex = uniqueId.indexOf("[method:");
            if (methodIndex > 0) {
                int endMethodIndex = uniqueId.indexOf("]", methodIndex);
                if (endMethodIndex > 0) {
                    String methodName = uniqueId.substring(methodIndex + 8, endMethodIndex);
                    // Remove any parameters if present
                    int parenIndex = methodName.indexOf('(');
                    if (parenIndex > 0) {
                        methodName = methodName.substring(0, parenIndex);
                    }
                    return methodName;
                }
            }
            // Fallback to display name
            return descriptor.getDisplayName();
        }
    }
}
