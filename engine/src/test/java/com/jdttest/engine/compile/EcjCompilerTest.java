package com.jdttest.engine.compile;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.jdttest.engine.api.Severity;

/** Proves the biggest technical assumption: ECJ compiles to real, runnable bytecode with no OSGi. */
class EcjCompilerTest {

    private final EcjCompiler compiler = new EcjCompiler();

    @Test
    void compilesValidSourceToRunnableBytecode(@TempDir Path dir) throws Exception {
        var src = dir.resolve("Greeter.java");
        Files.writeString(src, """
                package sample;
                public class Greeter {
                    public String greet(String name) { return "hola " + name; }
                }
                """);

        var result = compiler.compile(List.of(src), List.of(), 21);

        var loader = new MapClassLoader(result.classFiles(), getClass().getClassLoader());
        var greeter = loader.loadClass("sample.Greeter");
        var greeted = greeter.getMethod("greet", String.class)
                .invoke(greeter.getDeclaredConstructor().newInstance(), "mundo");

        assertThat(greeted).isEqualTo("hola mundo");
    }

    @Test
    void reportsErrorWithLocationForInvalidSource(@TempDir Path dir) throws Exception {
        var src = dir.resolve("Broken.java");
        Files.writeString(src, """
                package sample;
                public class Broken {
                    public int bad() { return "not an int"; }
                }
                """);

        var result = compiler.compile(List.of(src), List.of(), 21);

        var errors = result.diagnostics().stream().filter(d -> d.severity() == Severity.ERROR).toList();
        var softly = new SoftAssertions();
        softly.assertThat(result.success()).as("compile fails").isFalse();
        softly.assertThat(errors).as("has a type error").isNotEmpty();
        softly.assertThat(errors.getFirst().line()).as("error on the return line").isEqualTo(3L);
        softly.assertAll();
    }
}
