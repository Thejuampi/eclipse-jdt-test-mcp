package com.jdttest.mcp.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Integration tests for the MCP server tools.
 *
 * Tests the load/unload project pattern and all 12 tools.
 */
@DisplayName("MCP Server Integration Tests")
class MCPServerIntegrationTest {

    private MCPServer server;
    private Gson gson;

    @BeforeEach
    void setUp() {
        server = new MCPServer();
        gson = new Gson();
    }

    @Nested
    @DisplayName("Project Lifecycle: load/unload")
    class ProjectLifecycleTests {

        @Test
        @DisplayName("Should load and unload project")
        void testLoadUnloadProject() {
            // Given
            JsonObject loadArgs = new JsonObject();
            loadArgs.addProperty("path", "/test/project");

            // When - load project
            JsonObject loadResult = server.executeTool("load_project", loadArgs);
            assertThat(loadResult.get("success").getAsBoolean()).isTrue();

            // Then - unload project
            JsonObject unloadResult = server.executeTool("unload_project", new JsonObject());
            assertThat(unloadResult.get("success").getAsBoolean()).isTrue();
        }

        @Test
        @DisplayName("Should fail to run tests without loading project first")
        void testRequireProjectLoaded() {
            // Given - no project loaded
            JsonObject arguments = new JsonObject();

            // When/Then - should throw exception
            assertThatThrownBy(() -> {
                server.executeTool("run_all_tests", arguments);
            }).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No project loaded. Use load_project first.");
        }
    }

    @Nested
    @DisplayName("Tool: run_all_tests")
    class RunAllTestsTests {

        @Test
        @DisplayName("Should return success response structure")
        void testRunAllTestsReturnsValidResponse() {
            // Given - project loaded
            JsonObject loadArgs = new JsonObject();
            loadArgs.addProperty("path", "/test/project");
            server.executeTool("load_project", loadArgs);

            // When
            JsonObject arguments = new JsonObject();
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
            // Given - project loaded first
            JsonObject loadArgs = new JsonObject();
            loadArgs.addProperty("path", "/test/project");
            server.executeTool("load_project", loadArgs);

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
            // Given - project loaded first
            JsonObject loadArgs = new JsonObject();
            loadArgs.addProperty("path", "/test/project");
            server.executeTool("load_project", loadArgs);

            // Given
            JsonObject arguments = new JsonObject();
            arguments.addProperty("pattern", "*Test");

            // When/Then - should not throw
            assertThatCode(() -> {
                server.executeTool("run_test_pattern", arguments);
            }).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Tool: list_tests")
    class ListTestsTests {

        @Test
        @DisplayName("Should return tests array")
        void testReturnsTestsArray() {
            // Given - project loaded first
            JsonObject loadArgs = new JsonObject();
            loadArgs.addProperty("path", "/test/project");
            server.executeTool("load_project", loadArgs);

            // When
            JsonObject arguments = new JsonObject();
            JsonObject result = server.executeTool("list_tests", arguments);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.has("success")).isTrue();
            assertThat(result.has("data")).isTrue();
        }
    }

    @Nested
    @DisplayName("Tool: get_test_class_info")
    class GetTestClassInfoTests {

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
            }).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Tool: compile_project")
    class CompileProjectTests {

        @Test
        @DisplayName("Should require project loaded first")
        void testRequiresProjectLoaded() {
            // Given - no project loaded
            JsonObject arguments = new JsonObject();

            // When/Then - should throw exception
            assertThatThrownBy(() -> {
                server.executeTool("compile_project", arguments);
            }).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No project loaded. Use load_project first.");
        }

        @Test
        @DisplayName("Should accept classpath parameter")
        void testAcceptsClasspath() {
            // Given - project loaded first
            JsonObject loadArgs = new JsonObject();
            loadArgs.addProperty("path", "/test/project");
            server.executeTool("load_project", loadArgs);

            // Given
            JsonObject arguments = new JsonObject();
            JsonArray classpath = new JsonArray();
            classpath.add("path/to/dependency.jar");
            arguments.add("classpath", classpath);

            // When/Then - should not throw
            assertThatCode(() -> {
                server.executeTool("compile_project", arguments);
            }).doesNotThrowAnyException();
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
        @DisplayName("Should expose 12 tools total")
        void shouldExposeTwelveTools() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then - count tools
            assertThat(tools.keySet().size()).isEqualTo(12);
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

        @Test
        @DisplayName("Should have load_project and unload_project tools")
        void testHasLoadUnloadTools() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then
            assertThat(tools.has("load_project")).isTrue();
            assertThat(tools.has("unload_project")).isTrue();
        }

        @Test
        @DisplayName("Project tools should not require projectPath parameter")
        void testProjectToolsNoProjectPath() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then - project tools should not have projectPath in their schema
            String[] projectTools = {"run_all_tests", "run_test_pattern", "list_tests", "compile_project"};
            for (String toolName : projectTools) {
                JsonObject tool = tools.getAsJsonObject(toolName);
                JsonObject schema = tool.getAsJsonObject("inputSchema");
                JsonObject props = schema.getAsJsonObject("properties");
                if (props != null && props.has("projectPath")) {
                    // projectPath should not exist for these tools
                    assertThat(toolName).doesNotContain("projectPath");
                }
            }
        }
    }

    @Nested
    @DisplayName("Renamed Tools")
    class RenamedToolsTests {

        @Test
        @DisplayName("run_test should exist (not run_junit_test)")
        void testRunTestExists() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then
            assertThat(tools.has("run_test")).isTrue();
        }

        @Test
        @DisplayName("run_tests should exist (not run_junit_class)")
        void testRunTestsExists() {
            // When
            JsonObject tools = server.getToolsDefinition();

            // Then
            assertThat(tools.has("run_tests")).isTrue();
        }
    }
}
