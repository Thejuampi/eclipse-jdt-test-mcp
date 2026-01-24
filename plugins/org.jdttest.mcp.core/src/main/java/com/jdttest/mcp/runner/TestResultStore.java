package com.jdttest.mcp.runner;

import com.jdttest.mcp.model.TestResult;
import com.jdttest.mcp.model.TestResult.TestResultsSummary;

/**
 * Stores and manages test execution results.
 *
 * <p>This class provides thread-safe storage for test results, allowing
 * retrieval of the most recent test execution. It is used by {@link TestRunner}
 * to persist results for later retrieval via the MCP {@code get_test_results} tool.</p>
 *
 * <p>Key features:</p>
 * <ul>
 *   <li>Thread-safe result storage</li>
 *   <li>Support for result clearing</li>
 *   <li>Access to last execution results</li>
 * </ul>
 *
 * @see TestRunner
 * @see TestResultsSummary
 */
public class TestResultStore {

    /**
     * The last stored test results.
     * Uses volatile for visibility across threads.
     */
    private volatile TestResultsSummary lastResults;

    /**
     * Creates a new test result store with no initial results.
     */
    public TestResultStore() {
        this.lastResults = null;
    }

    /**
     * Stores test execution results.
     *
     * @param summary the test results summary to store
     */
    public void store(TestResultsSummary summary) {
        this.lastResults = summary;
    }

    /**
     * Returns the last stored test execution results.
     *
     * @return the last test results, or {@code null} if no results have been stored
     */
    public TestResultsSummary getLastResults() {
        return lastResults;
    }

    /**
     * Clears all stored test results.
     */
    public void clear() {
        this.lastResults = null;
    }

    /**
     * Checks if any results are currently stored.
     *
     * @return {@code true} if results are stored, {@code false} otherwise
     */
    public boolean hasResults() {
        return lastResults != null;
    }
}
