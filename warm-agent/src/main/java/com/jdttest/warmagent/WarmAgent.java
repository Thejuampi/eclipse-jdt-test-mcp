package com.jdttest.warmagent;

import java.lang.instrument.Instrumentation;

/**
 * The {@code -javaagent} for the warm test JVM. Its {@code premain} runs before
 * the daemon's {@code main} and stashes the JVM's {@link Instrumentation}, which
 * the daemon then uses to {@code redefineClasses} in place (Flavor B hotswap)
 * instead of discarding and rebuilding a classloader each run.
 *
 * <p>Dependency-free on purpose: an agent jar sits on the target's classpath, so
 * anything imported here could clash with the project under test. Only
 * {@code java.lang.instrument} is used, and the daemon reaches this class
 * reflectively — nothing else compiles against it.
 */
public final class WarmAgent {

    private static volatile Instrumentation instrumentation;

    private WarmAgent() {
    }

    public static void premain(String args, Instrumentation inst) {
        instrumentation = inst;
    }

    /** The JVM's {@link Instrumentation}, or {@code null} if this agent was not attached. */
    public static Instrumentation instrumentation() {
        return instrumentation;
    }
}
