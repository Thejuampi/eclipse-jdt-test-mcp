package com.jdttest.engine.test;

import java.util.ArrayList;
import java.util.List;

import com.jdttest.engine.api.TestReport;

/**
 * Parses the {@code JDTTEST-RESULT}/{@code JDTTEST-FAIL} lines that
 * {@link JUnitRunnerMain} prints into a {@link TestReport}. Shared by the cold
 * ({@link TestRunner}) and warm ({@link WarmJvmManager}) executors.
 */
final class TestReportParser {

    private TestReportParser() {
    }

    static TestReport parse(String output) {
        var found = 0;
        var succeeded = 0;
        var failed = 0;
        var aborted = 0;
        var skipped = 0;
        var timeMs = 0L;
        var failures = new ArrayList<String>();
        var sawResult = false;
        var redefined = 0;
        // A run with no hotswap line loaded fresh (cold run, or first warm run).
        var freshLoader = true;

        for (var line : output.split("\\R")) {
            if (line.startsWith("JDTTEST-RESULT")) {
                sawResult = true;
                found = intToken(line, "found");
                succeeded = intToken(line, "succeeded");
                failed = intToken(line, "failed");
                aborted = intToken(line, "aborted");
                skipped = intToken(line, "skipped");
                timeMs = longToken(line, "timeMs");
            } else if (line.startsWith("JDTTEST-FAIL ")) {
                failures.add(line.substring("JDTTEST-FAIL ".length()));
            } else if (line.startsWith("JDTTEST-FRAME ")) {
                failures.add("  at " + line.substring("JDTTEST-FRAME ".length()));
            } else if (line.startsWith("JDTTEST-HOTSWAP")) {
                redefined = intToken(line, "redefined");
                freshLoader = Boolean.parseBoolean(stringToken(line, "fresh"));
            }
        }
        if (!sawResult) {
            failures.add("runner produced no result — see raw output");
        }
        return new TestReport(found, succeeded, failed, aborted, skipped, timeMs,
                List.copyOf(failures), output, redefined, freshLoader);
    }

    private static int intToken(String line, String key) {
        return (int) longToken(line, key);
    }

    private static long longToken(String line, String key) {
        var value = stringToken(line, key);
        return value == null ? 0 : Long.parseLong(value);
    }

    private static String stringToken(String line, String key) {
        for (var token : line.split("\\s+")) {
            if (token.startsWith(key + "=")) {
                return token.substring(key.length() + 1);
            }
        }
        return null;
    }
}
