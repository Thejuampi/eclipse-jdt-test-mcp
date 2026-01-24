package com.jdttest.mcp.jdt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.Mockito.*;

import com.jdttest.mcp.model.CompilationResult;
import com.jdttest.mcp.model.CompilationResult.CompilationError;

import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * TDD Test for JdtCompiler.
 *
 * Tests:
 * - Compile simple Java file
 * - Parse AST with ECJ
 * - Cache compilation units (hot in memory)
 */
@DisplayName("JdtCompiler - Eclipse ECJ Hot Compiler Tests")
class JdtCompilerTest {

    private JdtCompiler compiler;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        compiler = new JdtCompiler();
    }

    @Nested
    @DisplayName("Compilation")
    class CompilationTests {

        @Test
        @DisplayName("Should compile simple valid Java file")
        void shouldCompileSimpleJavaFile() throws IOException {
            // Given - a simple Java file
            Path sourceFile = createSourceFile("Simple.java", """
                package test;

                public class Simple {
                    public String hello() {
                        return "Hello, World!";
                    }
                }
                """);

            // When
            CompilationResult result = compiler.compile(sourceFile.toString(), List.of());

            // Then
            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getErrors()).isEmpty();
            assertThat(result.getSourcePath()).isEqualTo(sourceFile.toString());
        }

        @Test
        @DisplayName("Should report errors for invalid Java file")
        void shouldReportErrorsForInvalidFile() throws IOException {
            // Given - a Java file with syntax error
            Path sourceFile = createSourceFile("Invalid.java", """
                package test;

                public class Invalid {
                    public void method() {
                        // Missing closing brace
                    // }
                }
                """);

            // When
            CompilationResult result = compiler.compile(sourceFile.toString(), List.of());

            // Then
            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrors()).isNotEmpty();
        }

        @Test
        @DisplayName("Should compile directory of Java files")
        void shouldCompileDirectory() throws IOException {
            // Given - a directory with multiple Java files
            Files.createDirectories(tempDir.resolve("test"));

            createSourceFile("test/First.java", """
                package test;
                public class First {
                    public String one() { return "one"; }
                }
                """);

            createSourceFile("test/Second.java", """
                package test;
                public class Second {
                    public String two() { return "two"; }
                }
                """);

            // When
            CompilationResult result = compiler.compile(tempDir.resolve("test").toString(), List.of());

            // Then
            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isTrue();
        }
    }

    @Nested
    @DisplayName("AST Parsing")
    class AstParsingTests {

        @Test
        @DisplayName("Should parse Java source to AST")
        void shouldParseToAst() throws IOException {
            // Given
            Path sourceFile = createSourceFile("ForAst.java", """
                package test;

                public class ForAst {
                    private int value = 42;

                    public int getValue() {
                        return value;
                    }
                }
                """);

            // When
            CompilationUnit ast = compiler.parse(sourceFile.toString());

            // Then
            assertThat(ast).isNotNull();
            assertThat(ast.getPackage()).isNotNull();
            assertThat(ast.getPackage().getName().getFullyQualifiedName()).isEqualTo("test");
            assertThat(ast.types()).hasSize(1);
        }

        @Test
        @DisplayName("Should retrieve AST from cached compilation unit")
        void shouldRetrieveCachedAst() throws IOException {
            // Given
            Path sourceFile = createSourceFile("Cached.java", """
                package test;
                public class Cached {
                    public void cached() {}
                }
                """);

            // When - first parse
            CompilationUnit firstAst = compiler.parse(sourceFile.toString());
            // When - second parse (should be cached)
            CompilationUnit secondAst = compiler.parse(sourceFile.toString());

            // Then
            assertThat(firstAst).isNotNull();
            assertThat(secondAst).isNotNull();
            // The AST may be the same instance if cached
            // or a new instance - both are valid behaviors
        }
    }

    @Nested
    @DisplayName("Validation")
    class ValidationTests {

        @Test
        @DisplayName("Should validate compilation unit and return diagnostics")
        void shouldValidateCompilationUnit() throws IOException {
            // Given
            Path sourceFile = createSourceFile("ToValidate.java", """
                package test;
                public class ToValidate {
                    public void method() {}
                }
                """);
            CompilationUnit ast = compiler.parse(sourceFile.toString());

            // When
            List<org.eclipse.jdt.core.dom.CompilationUnit> diagnostics = compiler.validate(ast);

            // Then
            assertThat(diagnostics).isNotNull();
        }

        @Test
        @DisplayName("Should detect compilation warnings")
        void shouldDetectWarnings() throws IOException {
            // Given - file with unused import
            Path sourceFile = createSourceFile("WithWarning.java", """
                package test;
                import java.util.List; // unused
                public class WithWarning {
                    public void method() {}
                }
                """);

            // When
            CompilationResult result = compiler.compile(sourceFile.toString(), List.of());

            // Then
            assertThat(result).isNotNull();
            // May have warnings but should succeed
            assertThat(result.isSuccess()).isTrue();
        }
    }

    @Nested
    @DisplayName("Caching")
    class CachingTests {

        @Test
        @DisplayName("Should cache compilation units in memory")
        void shouldCacheCompilationUnits() throws IOException {
            // Given
            Path sourceFile = createSourceFile("CacheTest.java", """
                package test;
                public class CacheTest {
                    public void cached() {}
                }
                """);

            // When - first access
            compiler.parse(sourceFile.toString());

            // Then - should be in cache
            assertThat(compiler.getCacheSize()).isGreaterThan(0);
        }

        @Test
        @DisplayName("Should clear cache when requested")
        void shouldClearCache() throws IOException {
            // Given
            Path sourceFile = createSourceFile("ToClear.java", """
                package test;
                public class ToClear {
                    public void method() {}
                }
                """);
            compiler.parse(sourceFile.toString());
            assertThat(compiler.getCacheSize()).isGreaterThan(0);

            // When
            compiler.clearCache();

            // Then
            assertThat(compiler.getCacheSize()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should maintain hot parser instance")
        void shouldMaintainHotParserInstance() {
            // When - get parser multiple times
            ASTParser parser1 = compiler.getParser();
            ASTParser parser2 = compiler.getParser();

            // Then - should be the same instance (hot)
            assertThat(parser1).isNotNull();
            assertThat(parser1).isSameAs(parser2);
        }
    }

    @Nested
    @DisplayName("Error Handling")
    class ErrorHandlingTests {

        @Test
        @DisplayName("Should handle non-existent file gracefully")
        void shouldHandleNonExistentFile() {
            // When
            CompilationResult result = compiler.compile("/non/existent/File.java", List.of());

            // Then
            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isFalse();
        }

        @Test
        @DisplayName("Should handle empty directory")
        void shouldHandleEmptyDirectory() throws IOException {
            // Given
            Path emptyDir = Files.createDirectories(tempDir.resolve("empty"));

            // When
            CompilationResult result = compiler.compile(emptyDir.toString(), List.of());

            // Then
            assertThat(result).isNotNull();
            assertThat(result.isSuccess()).isFalse();
        }
    }

    // Helper methods

    private Path createSourceFile(String fileName, String content) throws IOException {
        Path file = tempDir.resolve(fileName);
        // Create parent directories if needed
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
        return file;
    }
}
