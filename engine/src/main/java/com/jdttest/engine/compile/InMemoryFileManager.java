package com.jdttest.engine.compile;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaFileManager.Location;
import javax.tools.JavaFileObject;
import javax.tools.JavaFileObject.Kind;
import javax.tools.StandardJavaFileManager;

/**
 * Captures emitted bytecode in memory instead of writing {@code .class} files to
 * disk. Inputs (sourcepath/classpath) are delegated to the standard manager.
 *
 * <p>Keeping output off disk sidesteps the Windows file-locking problem for the
 * spike; the Phase 1 disk-backed variant will write generations to {@code out/gen-N}.
 */
final class InMemoryFileManager extends ForwardingJavaFileManager<StandardJavaFileManager> {

    private final Map<String, InMemoryClassFile> outputs = new LinkedHashMap<>();

    InMemoryFileManager(StandardJavaFileManager delegate) {
        super(delegate);
    }

    Map<String, InMemoryClassFile> outputs() {
        return outputs;
    }

    @Override
    public JavaFileObject getJavaFileForOutput(Location location, String className, Kind kind, FileObject sibling) {
        // ECJ hands us the internal form ("sample/Greeter"); normalize to the
        // dotted binary name callers expect ("sample.Greeter").
        var binaryName = className.replace('/', '.');
        // sibling is the source that produced this class — used to route the
        // written .class to the main vs test output dir.
        var origin = sibling == null ? null : sibling.toUri();
        var file = new InMemoryClassFile(binaryName, origin);
        outputs.put(binaryName, file);
        return file;
    }
}
