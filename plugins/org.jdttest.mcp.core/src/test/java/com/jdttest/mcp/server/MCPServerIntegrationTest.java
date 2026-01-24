package com.jdttest.mcp.server;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Integration tests for the new MCP server tools.
 *
 * Tests the 5 new tools:
 * - run_all_tests
 * - run_test_pattern
 * - list_tests
 * - get_test_class_info
 * - compile_project
 */
@DisplayName("MCP Server Integration Tests - New Tools")
class MCPServerIntegrationTest {

    private MCPServer server;
    private Gson gson;

    @BeforeEach
    void setUp() {
        server = new MCPServer();
        gson = new Gson();
    }

    @Nested
    @DisplayName("Tool: run_all_tests")
    class RunAllTestsTests {

        @Test
        @DisplayName("Should return success response structure")
        void testRunAllTestsReturnsValidResponse() {
            // Given
            JsonObject arguments = new JsonObject();

            // When
            JsonObject result = server.executeTool("run_all_tests", arguments);

            // Then - should have success and data fields
            assertThat(result).isNotNull();
            assertThat(result.has("success")).isTrue();
            assertThat(result.has("data")).isTrue();
            assertThat(result.get("success").getAsString()).isEqualTo("true");
        }
    }

    @Nested
    @DisplayName("Tool: run_test_pattern")
    class RunTestPatternTests {

        @Test
        @DisplayName("Should require pattern parameter")
        void testRequiresPatternParameter() {
            // Given - no pattern
            JsonObject arguments = new JsonObject();

            // When/Then - should throw exception
            assertThatThrownBy(() -> {
                server.executeTool("run_test_pattern", arguments);
            }).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("pattern is required");
        }

        @Test
        @DisplayName("Should accept pattern parameter")
        void testAcceptsPatternParameter() {
            // Given
            JsonObject arguments = new JsonObject();
            arguments.addProperty("pattern", "*Test");

            // When/Then - should not throw
            assertThatCode(() -> {
                server.executeTool("run_test_pattern", arguments);
            }).doesNotThrowException();
        }
    }

    @Nested
    @DisplayName("Tool: list_tests")
    class ListTestsTests {

        @Test
        @DisplayName("Should return tests array")
        void testReturnsTestsArray() {
            // Given
            JsonObject arguments = new JsonObject();
            arguments.addProperty("projectPath", "G:/dev/repos/memris");

            // When
            JsonObject result = server.executeTool("list_tests", arguments);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.has("success")).isTrue();
            assertThat(result.has("data")).isTrue();
        }
    }

    @Nested
    @DisplayName("Tool: get_test_class_info")
    {
        @Test
        @DisplayName("Should require className parameter")
        void testRequiresClassNameParameter() {
            // Given - no className
            JsonObject arguments = new JsonObject();

            // When/Then - should throw exception
            assertThatThrownBy(() -> {
                server.executeTool("get_test_class_info", arguments);
            }).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("className is required");
        }

        @Test
        @DisplayName("Should accept className parameter")
        void testAcceptsClassNameParameter() {
            // Given
            JsonObject arguments = new JsonObject();
            arguments.addProperty("className", "com.example.TestClass");

            // When/Then - should not throw
            assertThatCode(() -> {
                server.executeTool("get_test_class_info", arguments);
            }).doesNotThrowException();
        }
    }

    @Nested
    @DisplayName("Tool: compile_project")
    class CompileProjectTests {

        @Test
        @DisplayName("Should compile project with default path")
        void testCompileWithDefaultPath() {
            // Given - no projectPath (uses default)
            JsonObject arguments = new JsonObject();

            // When/Then - should not throw (uses default path)
            assertThatCode(() -> {
                server.executeTool("compile_project", arguments);
            }).doesNotThrowException();
        }

        @Test
        @DisplayName("Should accept custom project path")
        void testCompileWithCustomPath() {
            // Given
            JsonObject arguments = new JsonObject();
            arguments.addProperty("projectPath", "G:/dev/repos/memris");

            // When/Then - should not throw
            assertThatCode(() -> {
                server.executeTool("compile_project", arguments);
            }).doesNotThrowException();
        }

        @Test
        @DisplayName("Should accept classpath parameter")
        void testAcceptsClasspath() {
            // Given
            JsonObject arguments = new JsonObject();
            arguments.addProperty("projectPath", "G:/dev/repos/memris");
            JsonArray classpath = new JsonArray();
            classpath.add("path/to/dependency.jar");
            arguments.add("classpath", classpath);

            // When/Then - should not throw
            assertThatCode(() -> {
                server.executeTool("compile_project", arguments);
            }).doesNotThrowException();
        }
    }

    @Nested
    @DisplayName("Tools Definition Consistency")
    class ToolsDefinitionTests {

        @Test
        @DisplayName("All tools should have unique names")
        void testToolNamesAreUnique() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then - check for duplicates
            java.util.Set<String> names = new java.util.HashSet<>();
            tools.keySet().forEach(key -> {
                JsonObject tool = tools.getAsJsonObject(key);
                String name = tool.get("name").getAsString();
                assertThat(names).doesNotContain(name);
                names.add(name);
            });
        }

        @Test
        @DisplayName("All tools should have description")
        void testAllToolsHaveDescription() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then
            tools.keySet().forEach(key -> {
                JsonObject tool = tools.getAsJsonObject(key);
                assertThat(tool.has("description")).isTrue();
                assertThat(tool.get("description").getAsString()).isNotEmpty();
            });
        }

        @Test
        @DisplayName("All tools should have inputSchema")
        void testAllToolsHaveInputSchema() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then
            tools.keySet().forEach(key -> {
                JsonObject tool = tools.getAsJsonObject(key);
                assertThat(tool.has("inputSchema")).isTrue();
            });
        }

        @Test
        @DisplayName("Should expose 10 tools total")
        void shouldExposeTenTools() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then - count tools (5 new + 5 original = 10)
            assertThat(tools.keySet().size()).isEqualTo(10);
        }

        @Test
        @DisplayName("Tool names should be generic and framework-agnostic")
        void testToolNamesAreGeneric() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then - no JUnit-specific names
            tools.keySet().forEach(key -> {
                JsonObject tool = tools.getAsJsonObject(key);
                String name = tool.get("name").getAsString();
                assertThat(name).doesNotContain("junit");
                assertThat(name).doesNotContain("JUnit");
            });
        }
    }

    @Nested
    @DisplayName("Renamed Tools")
    class RenamedToolsTests {

        @Test
        @DisplayName("run_test should replace run_junit_test")
        void testRunTestExists() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then
            assertThat(tools.has("run_test")).isTrue();
            assertThat(tools.has("run_junit_test")).isFalse();
        }

        @Test
        @DisplayName("run_tests should replace run_junit_class")
        void testRunTestsExists() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then
            assertThat(tools.has("run_tests")).isTrue();
            assertThat(tools.has("run_junit_class")).isFalse();
        }
    }

    @Nested
    @DisplayName("End-to-End Message Handling")
    class EndToEndMessageHandlingTests {

        @Test
        @DisplayName("Should handle run_all_tests message")
        void testHandleRunAllTests() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "tools/call",
                    "params": {
                        "name": "run_all_tests",
                        "arguments": {
                            "projectPath": "G:/dev/repos/memris",
                            "coverage": false
                        }
                    }
                }
                """;

            // When
            JsonObject message = gson.fromJson(json, JsonObject.class);
            JsonObject response = server.executeTool("run_all_tests",
                message.getAsJsonObject("params").getAsJsonObject("arguments"));

            // Then
            assertThat(response.has("success")).isTrue();
        }

        @Test
        @DisplayName("Should handle run_test_pattern message")
        void testHandleRunTestPattern() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 2,
                    "method": "tools/call",
                    "params": {
                        "name": "run_test_pattern",
                        "arguments": {
                            "pattern": "*Integration*"
                        }
                    }
                }
                """;

            // When
            JsonObject message = gson.fromJson(json, JsonObject.class);
            JsonObject response = server.executeTool("run_test_pattern",
                message.getAsJsonObject("params").getAsJsonObject("arguments"));

            // Then
            assertThat(response.has("success")).isTrue();
        }

        @Test
        @DisplayName("Should handle list_tests message")
        void testHandleListTests() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 3,
                    "method": "tools/call",
                    "params": {
                        "name": "list_tests",
                        "arguments": {
                            "projectPath": "G:/dev/repos/memris"
                        }
                    }
                }
                """;

            // When
            JsonObject message = gson.fromJson(json, JsonObject.class);
            JsonObject response = server.executeTool("list_tests",
                message.getAsJsonObject("params").getAsJsonObject("arguments"));

            // Then
            assertThat(response.has("success")).isTrue();
        }
    }
}
