package com.jdttest.mcp.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * TDD Test for MCPProtocolHandler.
 *
 * Tests:
 * - Parse JSON-RPC messages
 * - Handle tool calls
 * - Format responses
 * - Error handling
 */
@DisplayName("MCPProtocolHandler - Protocol Handler Tests")
class MCPProtocolHandlerTest {

    private MCPProtocolHandler handler;

    @BeforeEach
    void setUp() {
        handler = new MCPProtocolHandler();
    }

    @Nested
    @DisplayName("Message Parsing")
    class MessageParsingTests {

        @Test
        @DisplayName("Should parse valid JSON-RPC request")
        void shouldParseValidRequest() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "initialize",
                    "params": {}
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then
            assertThat(message).isNotNull();
            assertThat(message.get("method").getAsString()).isEqualTo("initialize");
        }

        @Test
        @DisplayName("Should handle missing method field")
        void shouldHandleMissingMethod() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 1
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then - message should still parse
            assertThat(message).isNotNull();
            assertThat(message.has("method")).isFalse();
        }

        @Test
        @DisplayName("Should handle invalid JSON gracefully")
        void shouldHandleInvalidJson() {
            // Given
            String invalidJson = "{ invalid json }";

            // When
            JsonObject message = handler.parseMessage(invalidJson);

            // Then - should return null or handle gracefully
            assertThat(message).isNull();
        }

        @Test
        @DisplayName("Should extract message ID")
        void shouldExtractMessageId() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": "test-id-123",
                    "method": "ping"
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then
            assertThat(message).isNotNull();
            assertThat(message.get("id").getAsString()).isEqualTo("test-id-123");
        }
    }

    @Nested
    @DisplayName("Response Formatting")
    class ResponseFormattingTests {

        @Test
        @DisplayName("Should format success response")
        void shouldFormatSuccessResponse() {
            // Given
            JsonObject request = JsonParser.parseString("""
                {"jsonrpc": "2.0", "id": 1, "method": "ping"}
                """).getAsJsonObject();
            JsonObject result = new JsonObject();
            result.addProperty("message", "pong");

            // When
            String response = handler.formatSuccessResponse(request, result);

            // Then
            assertThat(response).isNotNull();
            JsonObject parsed = JsonParser.parseString(response).getAsJsonObject();
            assertThat(parsed.get("jsonrpc").getAsString()).isEqualTo("2.0");
            assertThat(parsed.has("result")).isTrue();
            assertThat(parsed.has("error")).isFalse();
        }

        @Test
        @DisplayName("Should format error response")
        void shouldFormatErrorResponse() {
            // Given
            int code = -32601;
            String message = "Method not found";
            String data = "Unknown method: test";

            // When
            String response = handler.formatErrorResponse(code, message, data);

            // Then
            assertThat(response).isNotNull();
            JsonObject parsed = JsonParser.parseString(response).getAsJsonObject();
            assertThat(parsed.get("jsonrpc").getAsString()).isEqualTo("2.0");
            assertThat(parsed.has("error")).isTrue();
            assertThat(parsed.getAsJsonObject("error").get("code").getAsInt()).isEqualTo(code);
        }

        @Test
        @DisplayName("Should include request ID in response")
        void shouldIncludeRequestId() {
            // Given
            JsonObject request = JsonParser.parseString("""
                {"jsonrpc": "2.0", "id": "my-id", "method": "test"}
                """).getAsJsonObject();
            JsonObject result = new JsonObject();
            result.addProperty("status", "ok");

            // When
            String response = handler.formatSuccessResponse(request, result);

            // Then
            JsonObject parsed = JsonParser.parseString(response).getAsJsonObject();
            assertThat(parsed.get("id").getAsString()).isEqualTo("my-id");
        }
    }

    @Nested
    @DisplayName("Method Detection")
    class MethodDetectionTests {

        @Test
        @DisplayName("Should detect initialize method")
        void shouldDetectInitializeMethod() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "initialize"
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then
            assertThat(handler.getMethod(message)).isEqualTo("initialize");
        }

        @Test
        @DisplayName("Should detect tools/list method")
        void shouldDetectToolsListMethod() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 2,
                    "method": "tools/list"
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then
            assertThat(handler.getMethod(message)).isEqualTo("tools/list");
        }

        @Test
        @DisplayName("Should detect tools/call method")
        void shouldDetectToolsCallMethod() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 3,
                    "method": "tools/call"
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then
            assertThat(handler.getMethod(message)).isEqualTo("tools/call");
        }
    }

    @Nested
    @DisplayName("Parameter Extraction")
    class ParameterExtractionTests {

        @Test
        @DisplayName("Should extract tool name from tools/call")
        void shouldExtractToolName() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "tools/call",
                    "params": {
                        "name": "run_junit_test",
                        "arguments": {
                            "className": "com.example.Test",
                            "methodName": "testSomething"
                        }
                    }
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then
            assertThat(handler.getToolName(message)).isEqualTo("run_junit_test");
        }

        @Test
        @DisplayName("Should extract tool arguments")
        void shouldExtractToolArguments() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "tools/call",
                    "params": {
                        "name": "run_junit_test",
                        "arguments": {
                            "className": "com.example.Test",
                            "methodName": "testSomething"
                        }
                    }
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);

            // Then
            JsonObject args = handler.getToolArguments(message);
            assertThat(args).isNotNull();
            assertThat(args.get("className").getAsString()).isEqualTo("com.example.Test");
        }
    }

    @Nested
    @DisplayName("Error Handling")
    class ErrorHandlingTests {

        @Test
        @DisplayName("Should handle null message")
        void shouldHandleNullMessage() {
            // When
            String method = handler.getMethod(null);

            // Then
            assertThat(method).isNull();
        }

        @Test
        @DisplayName("Should handle missing params")
        void shouldHandleMissingParams() {
            // Given
            String json = """
                {
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "tools/call"
                }
                """;

            // When
            JsonObject message = handler.parseMessage(json);
            JsonObject args = handler.getToolArguments(message);

            // Then
            assertThat(args).isNull();
        }

        @Test
        @DisplayName("Should format standard error codes")
        void shouldFormatStandardErrorCodes() {
            // Test various standard JSON-RPC error codes
            assertThat(handler.formatErrorResponse(-32700, "Parse error", null)).contains("-32700");
            assertThat(handler.formatErrorResponse(-32600, "Invalid Request", null)).contains("-32600");
            assertThat(handler.formatErrorResponse(-32601, "Method not found", null)).contains("-32601");
            assertThat(handler.formatErrorResponse(-32602, "Invalid params", null)).contains("-32602");
            assertThat(handler.formatErrorResponse(-32603, "Internal error", null)).contains("-32603");
        }
    }
}
