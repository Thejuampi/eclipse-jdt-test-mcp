package com.jdttest.engine.api;

import java.util.List;
import java.util.Map;

/**
 * Outcome of a compile.
 *
 * @param success     false if any diagnostic is an {@link Severity#ERROR}
 * @param diagnostics all messages (errors, warnings, info), in compiler order
 * @param classFiles  emitted bytecode keyed by binary class name
 *                    (e.g. {@code "com.foo.Bar"})
 */
public record CompileResult(
        boolean success,
        List<Diagnostic> diagnostics,
        Map<String, byte[]> classFiles) {
}
