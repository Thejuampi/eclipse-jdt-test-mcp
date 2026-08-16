package com.jdttest.mcp;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapperSupplier;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;

/**
 * Entry point: wires the JSON mapper and stdio transport, then starts the
 * server and stays alive. stdout carries JSON-RPC only — never log there.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws InterruptedException {
        var jsonMapper = new JacksonMcpJsonMapperSupplier().get();
        var transport = new StdioServerTransportProvider(jsonMapper);
        var server = new JdtToolServer().start(transport);

        Runtime.getRuntime().addShutdownHook(new Thread(server::closeGracefully));
        // The transport reads stdin on its own threads; block the main thread.
        Thread.currentThread().join();
    }
}
