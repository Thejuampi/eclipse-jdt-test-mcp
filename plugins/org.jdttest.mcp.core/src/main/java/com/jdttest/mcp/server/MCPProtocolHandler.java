package com.jdttest.mcp.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

/**
 * Handles MCP (Model Context Protocol) message parsing and formatting.
 *
 * <p>This class provides utilities for working with JSON-RPC messages
 * used by the MCP protocol. It handles parsing incoming messages,
 * extracting method names and parameters, and formatting responses.</p>
 *
 * <p>Key features:</p>
 * <ul>
 *   <li>Parse JSON-RPC messages</li>
 *   <li>Extract method names and parameters</li>
 *   <li>Format success and error responses</li>
 *   <li>Handle JSON parsing errors gracefully</li>
 * </ul>
 *
 * <p>Usage:</p>
 * <pre>{@code
 * MCPProtocolHandler handler = new MCPProtocolHandler();
 *
 * // Parse incoming message
 * JsonObject message = handler.parseMessage(jsonString);
 *
 * // Get method and parameters
 * String method = handler.getMethod(message);
 * JsonObject params = handler.getParams(message);
 *
 * // Format response
 * String response = handler.formatSuccessResponse(request, result);
 * }</pre>
 */
public class MCPProtocolHandler {

    /**
     * The GSON instance for JSON serialization/deserialization.
     */
    private final Gson gson;

    /**
     * Creates a new MCP protocol handler.
     */
    public MCPProtocolHandler() {
        this.gson = new GsonBuilder().setPrettyPrinting().create();
    }

    /**
     * Parses a JSON-RPC message string.
     *
     * @param json the JSON message string
     * @return the parsed JsonObject, or {@code null} if parsing fails
     */
    public JsonObject parseMessage(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }

        try {
            return JsonParser.parseString(json).getAsJsonObject();
        } catch (JsonSyntaxException e) {
            return null;
        }
    }

    /**
     * Extracts the method name from a JSON-RPC message.
     *
     * @param message the parsed JSON-RPC message
     * @return the method name, or {@code null} if not present
     */
    public String getMethod(JsonObject message) {
        if (message == null || !message.has("method")) {
            return null;
        }
        return message.get("method").getAsString();
    }

    /**
     * Extracts the message ID from a JSON-RPC message.
     *
     * @param message the parsed JSON-RPC message
     * @return the message ID, or {@code null} if not present
     */
    public Object getId(JsonObject message) {
        if (message == null || !message.has("id")) {
            return null;
        }
        return message.get("id");
    }

    /**
     * Extracts the params object from a JSON-RPC message.
     *
     * @param message the parsed JSON-RPC message
     * @return the params object, or {@code null} if not present
     */
    public JsonObject getParams(JsonObject message) {
        if (message == null || !message.has("params")) {
            return null;
        }
        return message.getAsJsonObject("params");
    }

    /**
     * Extracts the tool name from a tools/call message.
     *
     * @param message the parsed JSON-RPC message
     * @return the tool name, or {@code null} if not present
     */
    public String getToolName(JsonObject message) {
        JsonObject params = getParams(message);
        if (params == null || !params.has("name")) {
            return null;
        }
        return params.get("name").getAsString();
    }

    /**
     * Extracts the tool arguments from a tools/call message.
     *
     * @param message the parsed JSON-RPC message
     * @return the arguments object, or {@code null} if not present
     */
    public JsonObject getToolArguments(JsonObject message) {
        JsonObject params = getParams(message);
        if (params == null || !params.has("arguments")) {
            return null;
        }
        return params.getAsJsonObject("arguments");
    }

    /**
     * Formats a successful JSON-RPC response.
     *
     * @param request the original request message
     * @param result the result object to include in the response
     * @return the formatted JSON response string
     */
    public String formatSuccessResponse(JsonObject request, JsonObject result) {
        JsonObject response = new JsonObject();
        response.addProperty("jsonrpc", "2.0");

        if (request != null && request.has("id")) {
            response.add("id", request.get("id"));
        }

        response.add("result", result);

        return gson.toJson(response);
    }

    /**
     * Formats a JSON-RPC error response.
     *
     * @param code the error code (following JSON-RPC spec)
     * @param message the error message
     * @param data optional additional error data
     * @return the formatted JSON error response string
     */
    public String formatErrorResponse(int code, String message, String data) {
        JsonObject response = new JsonObject();
        response.addProperty("jsonrpc", "2.0");
        response.addProperty("id", (String) null);

        JsonObject error = new JsonObject();
        error.addProperty("code", code);
        error.addProperty("message", message);

        if (data != null) {
            error.addProperty("data", data);
        }

        response.add("error", error);

        return gson.toJson(response);
    }

    /**
     * Formats a JSON-RPC error response with a request ID.
     *
     * @param request the original request message
     * @param code the error code
     * @param message the error message
     * @param data optional additional error data
     * @return the formatted JSON error response string
     */
    public String formatErrorResponse(JsonObject request, int code, String message, String data) {
        JsonObject response = new JsonObject();
        response.addProperty("jsonrpc", "2.0");

        if (request != null && request.has("id")) {
            response.add("id", request.get("id"));
        } else {
            response.addProperty("id", (String) null);
        }

        JsonObject error = new JsonObject();
        error.addProperty("code", code);
        error.addProperty("message", message);

        if (data != null) {
            error.addProperty("data", data);
        }

        response.add("error", error);

        return gson.toJson(response);
    }

    /**
     * Standard JSON-RPC error codes.
     */
    public static class ErrorCodes {
        public static final int PARSE_ERROR = -32700;
        public static final int INVALID_REQUEST = -32600;
        public static final int METHOD_NOT_FOUND = -32601;
        public static final int INVALID_PARAMS = -32602;
        public static final int INTERNAL_ERROR = -32603;
    }
}
