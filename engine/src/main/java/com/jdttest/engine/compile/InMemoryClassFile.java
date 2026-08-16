package com.jdttest.engine.compile;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.URI;
import javax.tools.JavaFileObject.Kind;
import javax.tools.SimpleJavaFileObject;

/** A compiler output target that captures emitted {@code .class} bytes in memory. */
final class InMemoryClassFile extends SimpleJavaFileObject {

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final String binaryName;
    private final URI origin;

    InMemoryClassFile(String binaryName, URI origin) {
        super(URI.create("mem:///" + binaryName.replace('.', '/') + Kind.CLASS.extension), Kind.CLASS);
        this.binaryName = binaryName;
        this.origin = origin;
    }

    String binaryName() {
        return binaryName;
    }

    /** The source file that produced this class, or {@code null} if the compiler gave none. */
    URI origin() {
        return origin;
    }

    byte[] toByteArray() {
        return bytes.toByteArray();
    }

    @Override
    public OutputStream openOutputStream() {
        return bytes;
    }
}
