package com.jdttest.mcp.model;

import java.util.ArrayList;
import java.util.List;

public class CompilationResult {
    private boolean success;
    private String sourcePath;
    private long durationMs;
    private List<CompilationError> errors;
    private List<CompilationWarning> warnings;

    public CompilationResult() {
        this.errors = new ArrayList<>();
        this.warnings = new ArrayList<>();
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getSourcePath() {
        return sourcePath;
    }

    public void setSourcePath(String sourcePath) {
        this.sourcePath = sourcePath;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    public List<CompilationError> getErrors() {
        return errors;
    }

    public void addError(CompilationError error) {
        this.errors.add(error);
    }

    public List<CompilationWarning> getWarnings() {
        return warnings;
    }

    public void addWarning(CompilationWarning warning) {
        this.warnings.add(warning);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"success\":").append(success).append(",");
        sb.append("\"sourcePath\":\"").append(escapeJson(sourcePath)).append("\",");
        sb.append("\"durationMs\":").append(durationMs).append(",");
        sb.append("\"errorCount\":").append(errors.size()).append(",");
        sb.append("\"warningCount\":").append(warnings.size()).append(",");
        sb.append("\"errors\":[");
        for (int i = 0; i < errors.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(errors.get(i).toJson());
        }
        sb.append("],");
        sb.append("\"warnings\":[");
        for (int i = 0; i < warnings.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(warnings.get(i).toJson());
        }
        sb.append("]");
        sb.append("}");
        return sb.toString();
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    public static class CompilationError {
        private String path;
        private int line;
        private int column;
        private String message;

        public CompilationError(String path, int line, int column, String message) {
            this.path = path;
            this.line = line;
            this.column = column;
            this.message = message;
        }

        public String getPath() {
            return path;
        }

        public int getLine() {
            return line;
        }

        public int getColumn() {
            return column;
        }

        public String getMessage() {
            return message;
        }

        public String toJson() {
            return String.format(
                "{\"path\":\"%s\",\"line\":%d,\"column\":%d,\"message\":\"%s\"}",
                escapeJson(path), line, column, escapeJson(message)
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
    }

    public static class CompilationWarning {
        private String path;
        private int line;
        private int column;
        private String message;

        public CompilationWarning(String path, int line, int column, String message) {
            this.path = path;
            this.line = line;
            this.column = column;
            this.message = message;
        }

        public String getPath() {
            return path;
        }

        public int getLine() {
            return line;
        }

        public int getColumn() {
            return column;
        }

        public String getMessage() {
            return message;
        }

        public String toJson() {
            return String.format(
                "{\"path\":\"%s\",\"line\":%d,\"column\":%d,\"message\":\"%s\"}",
                escapeJson(path), line, column, escapeJson(message)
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
    }
}
