package com.jdttest.mcp.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class TestResult {
    private String className;
    private String methodName;
    private String status; // PASSED, FAILED, SKIPPED
    private String message;
    private String stackTrace;
    private long durationMs;
    private Instant timestamp;

    public TestResult() {
        this.timestamp = Instant.now();
    }

    public TestResult(String className, String methodName, String status) {
        this();
        this.className = className;
        this.methodName = methodName;
        this.status = status;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public String getMethodName() {
        return methodName;
    }

    public void setMethodName(String methodName) {
        this.methodName = methodName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public void setStackTrace(String stackTrace) {
        this.stackTrace = stackTrace;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String toJson() {
        return String.format(
            "{\"className\":\"%s\",\"methodName\":\"%s\",\"status\":\"%s\",\"message\":\"%s\",\"durationMs\":%d,\"timestamp\":\"%s\"}",
            escapeJson(className),
            escapeJson(methodName),
            status,
            escapeJson(message != null ? message : ""),
            durationMs,
            timestamp
        );
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public static class TestResultsSummary {
        private List<TestResult> results = new ArrayList<>();
        private Instant startTime;
        private Instant endTime;
        private int totalTests;
        private int passedTests;
        private int failedTests;
        private int skippedTests;
        private String className;
        private boolean coverageEnabled;
        private long durationMs;

        public TestResultsSummary() {
            this.startTime = Instant.now();
        }

        public void addResult(TestResult result) {
            results.add(result);
            totalTests++;
            switch (result.getStatus()) {
                case "PASSED":
                    passedTests++;
                    break;
                case "FAILED":
                    failedTests++;
                    break;
                case "SKIPPED":
                    skippedTests++;
                    break;
            }
        }

        public void finish() {
            this.endTime = Instant.now();
        }

        public List<TestResult> getResults() {
            return results;
        }

        public Instant getStartTime() {
            return startTime;
        }

        public Instant getEndTime() {
            return endTime;
        }

        public int getTotalTests() {
            return totalTests;
        }

        public int getPassedTests() {
            return passedTests;
        }

        public int getFailedTests() {
            return failedTests;
        }

        public int getSkippedTests() {
            return skippedTests;
        }

        public String getClassName() {
            return className;
        }

        public void setClassName(String className) {
            this.className = className;
        }

        public boolean isCoverageEnabled() {
            return coverageEnabled;
        }

        public void setCoverageEnabled(boolean coverageEnabled) {
            this.coverageEnabled = coverageEnabled;
        }

        public void setDurationMs(long durationMs) {
            this.durationMs = durationMs;
        }

        public long getDurationMs() {
            return durationMs > 0 ? durationMs : (endTime != null ? endTime.toEpochMilli() - startTime.toEpochMilli() : 0);
        }

        public String toJson() {
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"totalTests\":").append(totalTests).append(",");
            sb.append("\"passedTests\":").append(passedTests).append(",");
            sb.append("\"failedTests\":").append(failedTests).append(",");
            sb.append("\"skippedTests\":").append(skippedTests).append(",");
            sb.append("\"durationMs\":").append(getDurationMs()).append(",");
            sb.append("\"startTime\":\"").append(startTime).append("\",");
            sb.append("\"endTime\":\"").append(endTime != null ? endTime : "").append("\",");
            sb.append("\"results\":[");
            for (int i = 0; i < results.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(results.get(i).toJson());
            }
            sb.append("]");
            sb.append("}");
            return sb.toString();
        }
    }
}
