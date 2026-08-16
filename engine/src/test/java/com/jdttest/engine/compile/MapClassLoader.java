package com.jdttest.engine.compile;

import java.util.Map;

/** Loads classes from an in-memory {@code binaryName -> bytecode} map (test helper). */
final class MapClassLoader extends ClassLoader {

    private final Map<String, byte[]> classes;

    MapClassLoader(Map<String, byte[]> classes, ClassLoader parent) {
        super(parent);
        this.classes = classes;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        var bytes = classes.get(name);
        if (bytes == null) {
            throw new ClassNotFoundException(name);
        }
        return defineClass(name, bytes, 0, bytes.length);
    }
}
