package com.jdttest.mcp.model;

import java.util.ArrayList;
import java.util.List;

public class CoverageData {
    private String className;
    private int lineCovered;
    private int lineMissed;
    private int lineTotal;
    private double lineCoveragePercent;
    private int branchCovered;
    private int branchMissed;
    private int branchTotal;
    private double branchCoveragePercent;
    private int methodCovered;
    private int methodMissed;
    private int methodTotal;
    private double methodCoveragePercent;
    private int complexity;
    private List<LineCoverage> lines;

    public CoverageData() {
        this.lines = new ArrayList<>();
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public int getLineCovered() {
        return lineCovered;
    }

    public void setLineCovered(int lineCovered) {
        this.lineCovered = lineCovered;
    }

    public int getLineMissed() {
        return lineMissed;
    }

    public void setLineMissed(int lineMissed) {
        this.lineMissed = lineMissed;
    }

    public int getLineTotal() {
        return lineTotal;
    }

    public void setLineTotal(int lineTotal) {
        this.lineTotal = lineTotal;
    }

    public double getLineCoveragePercent() {
        return lineCoveragePercent;
    }

    public void setLineCoveragePercent(double lineCoveragePercent) {
        this.lineCoveragePercent = lineCoveragePercent;
    }

    public int getBranchCovered() {
        return branchCovered;
    }

    public void setBranchCovered(int branchCovered) {
        this.branchCovered = branchCovered;
    }

    public int getBranchMissed() {
        return branchMissed;
    }

    public void setBranchMissed(int branchMissed) {
        this.branchMissed = branchMissed;
    }

    public int getBranchTotal() {
        return branchTotal;
    }

    public void setBranchTotal(int branchTotal) {
        this.branchTotal = branchTotal;
    }

    public double getBranchCoveragePercent() {
        return branchCoveragePercent;
    }

    public void setBranchCoveragePercent(double branchCoveragePercent) {
        this.branchCoveragePercent = branchCoveragePercent;
    }

    public int getMethodCovered() {
        return methodCovered;
    }

    public void setMethodCovered(int methodCovered) {
        this.methodCovered = methodCovered;
    }

    public int getMethodMissed() {
        return methodMissed;
    }

    public void setMethodMissed(int methodMissed) {
        this.methodMissed = methodMissed;
    }

    public int getMethodTotal() {
        return methodTotal;
    }

    public void setMethodTotal(int methodTotal) {
        this.methodTotal = methodTotal;
    }

    public double getMethodCoveragePercent() {
        return methodCoveragePercent;
    }

    public void setMethodCoveragePercent(double methodCoveragePercent) {
        this.methodCoveragePercent = methodCoveragePercent;
    }

    public int getComplexity() {
        return complexity;
    }

    public void setComplexity(int complexity) {
        this.complexity = complexity;
    }

    public List<LineCoverage> getLines() {
        return lines;
    }

    public void setLines(List<LineCoverage> lines) {
        this.lines = lines;
    }

    public void addLine(LineCoverage line) {
        lines.add(line);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"className\":\"").append(escapeJson(className)).append("\",");
        sb.append("\"lineCovered\":").append(lineCovered).append(",");
        sb.append("\"lineMissed\":").append(lineMissed).append(",");
        sb.append("\"lineTotal\":").append(lineTotal).append(",");
        sb.append("\"lineCoveragePercent\":").append(String.format("%.2f", lineCoveragePercent)).append(",");
        sb.append("\"branchCovered\":").append(branchCovered).append(",");
        sb.append("\"branchMissed\":").append(branchMissed).append(",");
        sb.append("\"branchTotal\":").append(branchTotal).append(",");
        sb.append("\"branchCoveragePercent\":").append(String.format("%.2f", branchCoveragePercent)).append(",");
        sb.append("\"methodCovered\":").append(methodCovered).append(",");
        sb.append("\"methodMissed\":").append(methodMissed).append(",");
        sb.append("\"methodTotal\":").append(methodTotal).append(",");
        sb.append("\"methodCoveragePercent\":").append(String.format("%.2f", methodCoveragePercent)).append(",");
        sb.append("\"complexity\":").append(complexity).append(",");
        sb.append("\"lines\":[");
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(lines.get(i).toJson());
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

    public static class LineCoverage {
        private int lineNumber;
        private int coveredBranches;
        private int totalBranches;
        private boolean covered;

        public LineCoverage(int lineNumber, boolean covered) {
            this.lineNumber = lineNumber;
            this.covered = covered;
            this.coveredBranches = covered ? 1 : 0;
            this.totalBranches = 1;
        }

        public LineCoverage(int lineNumber, int coveredBranches, int totalBranches) {
            this.lineNumber = lineNumber;
            this.coveredBranches = coveredBranches;
            this.totalBranches = totalBranches;
            this.covered = coveredBranches > 0;
        }

        public int getLineNumber() {
            return lineNumber;
        }

        public boolean isCovered() {
            return covered;
        }

        public int getCoveredBranches() {
            return coveredBranches;
        }

        public int getTotalBranches() {
            return totalBranches;
        }

        public String toJson() {
            return String.format(
                "{\"lineNumber\":%d,\"covered\":%s,\"coveredBranches\":%d,\"totalBranches\":%d}",
                lineNumber, covered, coveredBranches, totalBranches
            );
        }
    }
}
