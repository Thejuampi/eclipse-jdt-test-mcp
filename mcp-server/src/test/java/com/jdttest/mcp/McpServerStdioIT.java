package com.jdttest.mcp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapperSupplier;
import io.modelcontextprotocol.spec.McpSchema;

/**
 * End-to-end check over the real stdio wire: spawns {@link Main} as a child
 * process, drives it with the official MCP client, and asserts the two tools
 * answer conformant results. This replaces the flaky shell smoke test — the
 * client keeps the connection open until each async result returns.
 */
class McpServerStdioIT {

    private static final Path REPO_ROOT = Path.of(System.getProperty("user.dir")).getParent();
    private static final Path SAMPLE = REPO_ROOT.resolve("samples/sample-maven");
    private static final Path PRICE_SERVICE = SAMPLE.resolve("src/main/java/demo/PriceService.java");
    private static final Path PRICE_SERVICE_TEST = SAMPLE.resolve("src/test/java/demo/PriceServiceTest.java");

    @Test
    void loadsProjectAndCompilesOverStdio() {
        assumeTrue(Files.exists(SAMPLE.resolve("pom.xml")), "sample-maven pom must exist");

        var jsonMapper = new JacksonMcpJsonMapperSupplier().get();
        var server = ServerParameters.builder(javaExecutable())
                .args("-cp", System.getProperty("java.class.path"), "com.jdttest.mcp.Main")
                .build();
        var transport = new StdioClientTransport(server, jsonMapper);

        try (var client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(60))
                .build()) {

            var init = client.initialize();
            var tools = client.listTools().tools().stream().map(McpSchema.Tool::name).toList();
            var loaded = client.callTool(new McpSchema.CallToolRequest(
                    "load_project", Map.of("projectDir", SAMPLE.toString())));
            // Compile main + test with our tool (no Maven) so run_test sees classes
            // our compiler wrote — the closed edit->compile->run loop.
            var compiled = client.callTool(new McpSchema.CallToolRequest(
                    "compile", Map.of("files", List.of(PRICE_SERVICE.toString(), PRICE_SERVICE_TEST.toString()))));
            var tested = client.callTool(new McpSchema.CallToolRequest(
                    "run_test", Map.of("testClass", "demo.PriceServiceTest")));

            var softly = new SoftAssertions();
            softly.assertThat(init.serverInfo().name()).isEqualTo("eclipse-jdt-test-mcp");
            softly.assertThat(tools).contains("load_project", "compile", "run_test");
            softly.assertThat(loaded.isError()).isFalse();
            softly.assertThat(textOf(loaded)).contains("Loaded");
            softly.assertThat(compiled.isError()).isFalse();
            softly.assertThat(textOf(compiled)).contains("OK").contains("0 error(s)");
            softly.assertThat(tested.isError()).as("run_test isError").isFalse();
            softly.assertThat(textOf(tested)).as("run_test text").contains("PASS").contains("succeeded=1");
            softly.assertAll();
        }
    }

    private static String textOf(McpSchema.CallToolResult result) {
        return result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(c -> ((McpSchema.TextContent) c).text())
                .findFirst()
                .orElse("");
    }

    private static String javaExecutable() {
        var bin = Path.of(System.getProperty("java.home"), "bin");
        var windows = System.getProperty("os.name").toLowerCase().contains("win");
        return bin.resolve(windows ? "java.exe" : "java").toString();
    }
}
