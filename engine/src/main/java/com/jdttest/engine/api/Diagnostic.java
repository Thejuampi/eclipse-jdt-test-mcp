package com.jdttest.engine.api;

/**
 * A compiler message, in UI-agnostic terms so it maps losslessly to both an MCP
 * text payload and an LSP {@code Diagnostic}.
 *
 * <p>{@code line} and {@code column} are 1-based (as the compiler reports them);
 * {@code startOffset}/{@code endOffset} are 0-based character offsets into the
 * source file. {@code code} is the compiler's diagnostic code and may be null.
 */
public record Diagnostic(
        String file,
        long line,
        long column,
        long startOffset,
        long endOffset,
        Severity severity,
        String message,
        String code) {
}
