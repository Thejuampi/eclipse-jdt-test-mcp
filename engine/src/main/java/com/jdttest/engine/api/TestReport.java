package com.jdttest.engine.api;

import java.util.List;

/**
 * Outcome of running one test class or method.
 *
 * @param found     tests discovered by the selector
 * @param succeeded tests that passed
 * @param failed    tests that failed an assertion or threw
 * @param aborted   tests skipped by a failed assumption at runtime
 * @param skipped   tests disabled before execution
 * @param timeMs      wall-clock execution time inside the child JVM
 * @param failures    one line per failure: {@code <display name> | <throwable>}
 * @param rawOutput   the child process stdout, for diagnosis
 * @param redefined   classes hot-swapped in place before this run (Flavor B); 0 for a cold run
 * @param freshLoader true when this run used a fresh classloader (first warm run,
 *                    a cold run, or the fallback after a rejected redefine)
 */
public record TestReport(
        int found,
        int succeeded,
        int failed,
        int aborted,
        int skipped,
        long timeMs,
        List<String> failures,
        String rawOutput,
        int redefined,
        boolean freshLoader) {

    /** True when at least one test ran and none failed or aborted. */
    public boolean success() {
        return found > 0 && failed == 0 && aborted == 0;
    }

    /** True when changed classes were redefined in place rather than reloaded. */
    public boolean hotSwapped() {
        return redefined > 0 && !freshLoader;
    }
}
