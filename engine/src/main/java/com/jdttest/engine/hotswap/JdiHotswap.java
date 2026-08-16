package com.jdttest.engine.hotswap;

import java.io.IOException;
import java.util.Map;

import com.sun.jdi.Bootstrap;
import com.sun.jdi.Method;
import com.sun.jdi.ReferenceType;
import com.sun.jdi.VirtualMachine;
import com.sun.jdi.connect.AttachingConnector;
import com.sun.jdi.connect.IllegalConnectorArgumentsException;
import com.sun.jdi.event.BreakpointEvent;
import com.sun.jdi.event.Event;
import com.sun.jdi.event.EventSet;
import com.sun.jdi.request.BreakpointRequest;
import com.sun.jdi.request.EventRequest;

/**
 * Live connection to a running JVM over JDWP for hot code replace and
 * debugger-style edits. Flavor A of the plan: attach to the user's running app.
 *
 * <p>The target must start with JDWP enabled, e.g.
 * {@code -agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:PORT}.
 * Stock HotSpot allows method-body redefinition only (no add/remove of methods
 * or fields); {@link #canRedefine()} reports the VM's capability.
 *
 * <p>All JDI types stay inside this class. Callers see only strings and ints.
 */
public final class JdiHotswap implements AutoCloseable {

    private final VirtualMachine vm;
    private BreakpointRequest armed;

    private JdiHotswap(VirtualMachine vm) {
        this.vm = vm;
    }

    /** Attach to a JVM that is already listening for a socket debugger. */
    public static JdiHotswap attach(String host, int port) {
        var connector = socketAttachConnector();
        var arguments = connector.defaultArguments();
        arguments.get("hostname").setValue(host);
        arguments.get("port").setValue(Integer.toString(port));
        try {
            return new JdiHotswap(connector.attach(arguments));
        } catch (IOException | IllegalConnectorArgumentsException e) {
            throw new IllegalStateException("JDI attach failed on " + host + ":" + port, e);
        }
    }

    public boolean canRedefine() {
        return vm.canRedefineClasses();
    }

    /** Replace the bytecode of an already-loaded class (method bodies only on stock HotSpot). */
    public void redefine(String binaryName, byte[] bytecode) {
        try {
            vm.redefineClasses(Map.of(referenceType(binaryName), bytecode));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Redefine failed for " + binaryName, e);
        }
    }

    /**
     * Arm a one-shot breakpoint at the entry of {@code method}. The next time the
     * target calls it, the calling thread suspends until
     * {@link #resumeSettingIntLocal(String, int)} runs. Set this before the call
     * happens.
     */
    public void armEntryBreakpoint(String binaryName, String method) {
        var target = firstMethod(binaryName, method);
        var request = vm.eventRequestManager().createBreakpointRequest(target.location());
        request.setSuspendPolicy(EventRequest.SUSPEND_EVENT_THREAD);
        request.enable();
        this.armed = request;
    }

    /**
     * Wait for the armed breakpoint to hit, set the int local {@code varName} in
     * the top frame to {@code value}, then resume. This is the debugger "change a
     * variable while stopped" edit.
     */
    public void resumeSettingIntLocal(String varName, int value) {
        if (armed == null) {
            throw new IllegalStateException("No breakpoint armed");
        }
        try {
            var set = awaitBreakpoint(armed);
            try {
                var frame = firstBreakpoint(set).thread().frame(0);
                var local = frame.visibleVariableByName(varName);
                frame.setValue(local, vm.mirrorOf(value));
            } finally {
                set.resume();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed setting local '" + varName + "'", e);
        } finally {
            vm.eventRequestManager().deleteEventRequest(armed);
            armed = null;
        }
    }

    private EventSet awaitBreakpoint(BreakpointRequest request) throws InterruptedException {
        var queue = vm.eventQueue();
        while (true) {
            var set = queue.remove();
            var mine = false;
            for (Event event : set) {
                if (event instanceof BreakpointEvent hit && hit.request().equals(request)) {
                    mine = true;
                }
            }
            if (mine) {
                return set;
            }
            set.resume();
        }
    }

    private static BreakpointEvent firstBreakpoint(EventSet set) {
        for (Event event : set) {
            if (event instanceof BreakpointEvent hit) {
                return hit;
            }
        }
        throw new IllegalStateException("Event set held no breakpoint");
    }

    private Method firstMethod(String binaryName, String method) {
        var methods = referenceType(binaryName).methodsByName(method);
        if (methods.isEmpty()) {
            throw new IllegalStateException("No method '" + method + "' on " + binaryName);
        }
        return methods.get(0);
    }

    private ReferenceType referenceType(String binaryName) {
        var types = vm.classesByName(binaryName);
        if (types.isEmpty()) {
            throw new IllegalStateException("Class not loaded in target JVM: " + binaryName);
        }
        return types.get(0);
    }

    private static AttachingConnector socketAttachConnector() {
        return Bootstrap.virtualMachineManager().attachingConnectors().stream()
                .filter(connector -> "com.sun.jdi.SocketAttach".equals(connector.name()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No SocketAttach connector available"));
    }

    @Override
    public void close() {
        try {
            vm.dispose();
        } catch (RuntimeException ignored) {
            // The target VM may already be gone; nothing to clean up.
        }
    }
}
