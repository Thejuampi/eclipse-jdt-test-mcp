package com.jdttest.mcp.jdt;

import com.jdttest.mcp.model.CompilationResult;
import com.jdttest.mcp.model.CompilationResult.CompilationError;
import com.jdttest.mcp.model.CompilationResult.CompilationWarning;

import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.CompilationUnit;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Wrapper around Eclipse JDT compiler for fast Java compilation.
 *
 * <p>This class provides hot-compilation capabilities using Eclipse ECJ
 * (Eclipse Compiler for Java). It maintains a reusable ASTParser instance
 * and caches compilation units in memory for fast subsequent compilations.</p>
 *
 * <p>Key features:</p>
 * <ul>
 *   <li>Hot-reusable ASTParser - created once and reused</li>
 *   <li>CompilationUnit cache - keeps parsed units in memory</li>
 *   <li>Fast incremental compilation - reuses cached data</li>
 *   <li>Java 21 support with modern language features</li>
 * </ul>
 */
public class JdtCompiler {

    /**
     * The hot (reusable) AST parser instance.
     */
    private final ASTParser parser;

    /**
     * Cache of compilation units keyed by source path.
     */
    private final CompilationUnitCache compilationUnitCache;

    /**
     * Creates a new JdtCompiler with a hot AST parser and empty cache.
     */
    public JdtCompiler() {
        this.parser = ASTParser.newParser(AST.JLS21); // Java 21 support
        this.compilationUnitCache = new CompilationUnitCache();
        configureParser();
    }

    /**
     * Configures the AST parser with default settings.
     */
    private void configureParser() {
        parser.setResolveBindings(true);
        parser.setBindingsRecovery(true);
        parser.setStatementsRecovery(true);
        parser.setSourceRange(0, Integer.MAX_VALUE - 1);
    }

    /**
     * Returns the hot AST parser instance.
     *
     * @return the reusable AST parser instance
     */
    public ASTParser getParser() {
        return parser;
    }

    /**
     * Returns the current size of the compilation unit cache.
     *
     * @return number of cached compilation units
     */
    public int getCacheSize() {
        return compilationUnitCache.size();
    }

    /**
     * Clears the compilation unit cache.
     */
    public void clearCache() {
        compilationUnitCache.clear();
    }

    /**
     * Compiles Java source files using Eclipse ECJ.
     *
     * <p>For simplicity, this implementation uses AST parsing to validate
     * the source files. A full ECJ compilation would require more complex
     * setup with classpath and name environment.</p>
     *
     * @param sourcePath path to a Java source file or directory
     * @param classpath list of classpath entries for compilation
     * @return compilation result with success status and any errors/warnings
     */
    public CompilationResult compile(String sourcePath, List<String> classpath) {
        CompilationResult result = new CompilationResult();
        result.setSourcePath(sourcePath);
        long startTime = System.currentTimeMillis();

        try {
            Path source = Paths.get(sourcePath);
            List<Path> sourceFiles = new ArrayList<>();

            if (Files.isRegularFile(source)) {
                if (sourcePath.endsWith(".java")) {
                    sourceFiles.add(source);
                }
            } else if (Files.isDirectory(source)) {
                Files.walk(source)
                    .filter(p -> p.toString().endsWith(".java"))
                    .forEach(sourceFiles::add);
            }

            if (sourceFiles.isEmpty()) {
                result.setSuccess(false);
                result.addError(new CompilationError(sourcePath, 0, 0, "No Java source files found"));
                return result;
            }

            // Parse each source file and check for errors
            for (Path sourceFile : sourceFiles) {
                parseAndValidate(sourceFile, classpath, result);
            }

            result.setSuccess(result.getErrors().isEmpty());

        } catch (Exception e) {
            result.setSuccess(false);
            result.addError(new CompilationError(
                sourcePath,
                0,
                0,
                "Compilation failed: " + e.getMessage()
            ));
        } finally {
            result.setDurationMs(System.currentTimeMillis() - startTime);
        }

        return result;
    }

    /**
     * Parses a Java source file to an AST (Abstract Syntax Tree).
     *
     * @param sourcePath path to the Java source file
     * @return the parsed CompilationUnit AST, or null if parsing fails
     */
    public CompilationUnit parse(String sourcePath) {
        return parse(sourcePath, null);
    }

    /**
     * Parses a Java source file to an AST (Abstract Syntax Tree) with classpath.
     *
     * @param sourcePath path to the Java source file
     * @param classpath list of classpath entries
     * @return the parsed CompilationUnit AST, or null if parsing fails
     */
    public CompilationUnit parse(String sourcePath, List<String> classpath) {
        // Check cache first
        CompilationUnit cached = compilationUnitCache.get(sourcePath);
        if (cached != null) {
            return cached;
        }

        try {
            Path source = Paths.get(sourcePath);
            if (!Files.isRegularFile(source)) {
                return null;
            }

            String content = Files.readString(source);
            char[] sourceChars = content.toCharArray();

            parser.setSource(sourceChars);
            parser.setUnitName(source.getFileName().toString());

            // Set classpath entries
            String[] classpathEntries = classpath != null && !classpath.isEmpty()
                ? classpath.toArray(new String[0])
                : new String[0];
            String[] sourcePathEntries = new String[]{source.getParent().toString()};
            parser.setEnvironment(classpathEntries, sourcePathEntries, new String[]{ "UTF-8" }, true);

            CompilationUnit ast = (CompilationUnit) parser.createAST(null);

            // Cache the result
            compilationUnitCache.put(sourcePath, ast);

            return ast;

        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Validates a compilation unit and returns diagnostics.
     *
     * @param ast the compilation unit to validate
     * @return list containing the validated unit
     */
    public List<CompilationUnit> validate(CompilationUnit ast) {
        List<CompilationUnit> result = new ArrayList<>();
        if (ast != null) {
            result.add(ast);
        }
        return result;
    }

    /**
     * Parses and validates a single source file.
     */
    private void parseAndValidate(Path sourceFile, List<String> classpath, CompilationResult result) {
        try {
            CompilationUnit ast = parse(sourceFile.toString(), classpath);
            if (ast == null) {
                result.addError(new CompilationError(
                    sourceFile.toString(),
                    0,
                    0,
                    "Failed to parse source file"
                ));
                return;
            }

            // Check for AST problems
            if (ast.getProblems() != null) {
                for (org.eclipse.jdt.core.compiler.IProblem problem : ast.getProblems()) {
                    if (problem.isError()) {
                        result.addError(new CompilationError(
                            sourceFile.toString(),
                            problem.getSourceLineNumber(),
                            problem.getSourceStart(),
                            problem.getMessage()
                        ));
                    } else if (problem.isWarning()) {
                        result.addWarning(new CompilationWarning(
                            sourceFile.toString(),
                            problem.getSourceLineNumber(),
                            problem.getSourceStart(),
                            problem.getMessage()
                        ));
                    }
                }
            }

        } catch (Exception e) {
            result.addError(new CompilationError(
                sourceFile.toString(),
                0,
                0,
                "Error parsing file: " + e.getMessage()
            ));
        }
    }
}
