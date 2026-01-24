package com.jdttest.mcp.coverage;

import com.jdttest.mcp.model.CoverageData;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * JaCoCo coverage agent for code coverage collection.
 *
 * <p>This class provides optional code coverage collection using JaCoCo
 * (Java Code Coverage). For now, this is a simplified implementation
 * that can be enhanced later with full JaCoCo integration.</p>
 *
 * <p>Key features:</p>
 * <ul>
 *   <li>Conditional enablement - disabled by default for fast execution</li>
 *   <li>Thread-safe coverage data collection</li>
 * </ul>
 */
public class CoverageAgent {

    /**
     * Whether coverage collection is enabled.
     */
    private volatile boolean enabled;

    /**
     * Whether coverage data has been collected.
     */
    private final AtomicBoolean hasData;

    /**
     * Creates a new CoverageAgent with coverage enabled.
     */
    public CoverageAgent() {
        this.enabled = true;
        this.hasData = new AtomicBoolean(false);
    }

    /**
     * Checks if coverage collection is enabled.
     *
     * @return {@code true} if coverage is enabled, {@code false} otherwise
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Sets whether coverage collection is enabled.
     *
     * @param enabled {@code true} to enable coverage, {@code false} to disable
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Checks if any coverage data has been collected.
     *
     * @return {@code true} if coverage data is available, {@code false} otherwise
     */
    public boolean hasData() {
        return hasData.get();
    }

    /**
     * Executes a runnable with coverage collection.
     *
     * <p>If coverage is disabled, the runnable is still executed but no
     * coverage data is collected.</p>
     *
     * @param runnable the runnable to execute
     * @return the coverage execution result
     */
    public CoverageExecutionResult executeWithCoverage(Runnable runnable) {
        CoverageExecutionResult result = new CoverageExecutionResult();

        if (!enabled) {
            // Execute without coverage collection
            executeRunnable(runnable, result);
            return result;
        }

        // Execute with coverage collection (simplified for now)
        executeRunnable(runnable, result);
        hasData.set(true);

        return result;
    }

    /**
     * Executes a runnable and captures the result.
     */
    private void executeRunnable(Runnable runnable, CoverageExecutionResult result) {
        try {
            if (runnable != null) {
                runnable.run();
            }
            result.setExecutionSuccess(true);
        } catch (Throwable t) {
            result.setThrowable(t);
            result.setExecutionSuccess(false);
        }
    }

    /**
     * Gets coverage data for a specific class.
     *
     * <p>Returns empty coverage for now - can be enhanced with full JaCoCo integration.</p>
     *
     * @param className the fully qualified class name
     * @return the coverage data
     */
    public CoverageData getCoverage(String className) {
        CoverageData coverage = new CoverageData();
        coverage.setClassName(className);

        // Return empty coverage for now
        coverage.setLineTotal(0);
        coverage.setLineCovered(0);
        coverage.setLineMissed(0);
        coverage.setLineCoveragePercent(0);

        return coverage;
    }

    /**
     * Generates a coverage report as a string.
     *
     * @return the coverage report
     */
    public String generateReport() {
        if (!hasData()) {
            return "No coverage data available";
        }

        return "Coverage collection is enabled but full JaCoCo integration is pending.";
    }

    /**
     * Resets all coverage data.
     */
    public void reset() {
        hasData.set(false);
    }

    /**
     * Result of executing a runnable with coverage collection.
     */
    public static class CoverageExecutionResult {
        private boolean executionSuccess = false;
        private Throwable throwable;

        /**
         * Returns whether the execution succeeded.
         *
         * @return {@code true} if execution succeeded, {@code false} otherwise
         */
        public boolean getExecutionSuccess() {
            return executionSuccess;
        }

        /**
         * Sets whether the execution succeeded.
         *
         * @param executionSuccess the execution success status
         */
        public void setExecutionSuccess(boolean executionSuccess) {
            this.executionSuccess = executionSuccess;
        }

        /**
         * Returns the throwable if execution failed.
         *
         * @return the throwable, or {@code null} if execution succeeded
         */
        public Throwable getThrowable() {
            return throwable;
        }

        /**
         * Sets the throwable from a failed execution.
         *
         * @param throwable the throwable
         */
        public void setThrowable(Throwable throwable) {
            this.throwable = throwable;
        }
    }
}
