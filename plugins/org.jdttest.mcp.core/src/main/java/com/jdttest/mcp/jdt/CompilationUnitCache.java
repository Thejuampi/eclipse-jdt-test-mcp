package com.jdttest.mcp.jdt;

import org.eclipse.jdt.core.dom.CompilationUnit;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Cache for Eclipse JDT CompilationUnit AST nodes.
 *
 * <p>This class provides an in-memory cache of parsed compilation units
 * to enable fast retrieval and reuse of AST representations. The cache
 * is thread-safe and can be accessed concurrently.</p>
 *
 * <p>Key features:</p>
 * <ul>
 *   <li>Thread-safe operations using ConcurrentHashMap</li>
 *   <li>Keyed by source file path</li>
 *   <li>Supports size tracking</li>
 *   <li>Supports cache clearing</li>
 * </ul>
 *
 * <p>The cache is used by {@link JdtCompiler} to store parsed ASTs
 * for fast subsequent access without reparsing the source.</p>
 */
public class CompilationUnitCache {

    /**
     * The backing map storing compilation units keyed by source path.
     */
    private final ConcurrentHashMap<String, CompilationUnit> cache;

    /**
     * Creates a new empty compilation unit cache.
     */
    public CompilationUnitCache() {
        this.cache = new ConcurrentHashMap<>();
    }

    /**
     * Retrieves a compilation unit from the cache.
     *
     * @param sourcePath the source file path used as the cache key
     * @return the cached CompilationUnit, or {@code null} if not cached
     */
    public CompilationUnit get(String sourcePath) {
        return cache.get(sourcePath);
    }

    /**
     * Stores a compilation unit in the cache.
     *
     * @param sourcePath the source file path to use as the cache key
     * @param compilationUnit the compilation unit to cache
     */
    public void put(String sourcePath, CompilationUnit compilationUnit) {
        cache.put(sourcePath, compilationUnit);
    }

    /**
     * Removes a compilation unit from the cache.
     *
     * @param sourcePath the source file path of the compilation unit to remove
     * @return the removed compilation unit, or {@code null} if not present
     */
    public CompilationUnit remove(String sourcePath) {
        return cache.remove(sourcePath);
    }

    /**
     * Checks if a compilation unit is cached for the given source path.
     *
     * @param sourcePath the source file path to check
     * @return {@code true} if a compilation unit is cached, {@code false} otherwise
     */
    public boolean contains(String sourcePath) {
        return cache.containsKey(sourcePath);
    }

    /**
     * Returns the number of compilation units currently cached.
     *
     * @return the cache size
     */
    public int size() {
        return cache.size();
    }

    /**
     * Clears all entries from the cache.
     */
    public void clear() {
        cache.clear();
    }

    /**
     * Checks if the cache is empty.
     *
     * @return {@code true} if the cache contains no entries, {@code false} otherwise
     */
    public boolean isEmpty() {
        return cache.isEmpty();
    }
}
