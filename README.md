# Eclipse JDT Test MCP Server

Fast Java development feedback for AI coding harnesses (Claude Code, Codex, opencode) and, later, editors over LSP. It turns a slow Maven edit loop into near-instant feedback across three pillars:

1. **Compile fast** — recompile a changed file (and its dependents) with the Eclipse compiler (ECJ), straight to bytecode. No build tool on the loop.
2. **Run one test instantly** — a warm, reused test JVM runs a single class or method and reports pass/fail with the failing `file:line`.
3. **Hotswap** — edit a method body and the change is redefined into the still-running test JVM, no restart.

**Maven stays out of the edit loop.** It runs once, only to resolve the dependency jar list, and that result is cached on disk by `pom.xml` hash. Recompiling and re-running never invoke Maven.

## Modules

Single Gradle build (Kotlin DSL), no OSGi.

| Module | Role |
| --- | --- |
| `:engine` | UI-agnostic core: project discovery, classpath resolve, ECJ compile-to-disk, warm test JVM, hotswap. Imports no MCP or LSP types. |
| `:warm-agent` | The `-javaagent` jar for the warm test JVM. Its `premain` stashes `Instrumentation` so changed classes can be redefined in place (Flavor B hotswap). Near-zero dependencies. |
| `:mcp-server` | The MCP adapter over `:engine`. Maps three tools to engine services over stdio. |

## Requirements

- JDK 21+
- The bundled Gradle wrapper (Gradle 8.5)
- `mvn` on `PATH` — used only for the one-time dependency resolve of a target Maven project

## Build

```bash
# Linux/macOS
./gradlew :mcp-server:installDist

# Windows
gradlew.bat :mcp-server:installDist
```

This produces a self-contained launcher and a `lib/` of plain jars at:

```
mcp-server/build/install/mcp-server/bin/mcp-server       (Linux/macOS)
mcp-server/build/install/mcp-server/bin/mcp-server.bat   (Windows)
```

Use this distribution, **not a single fat jar** — Flavor B hotswap needs `warm-agent` to stay a standalone `.jar` on the classpath, which the fat-jar layout would hide.

## Run

```bash
mcp-server/build/install/mcp-server/bin/mcp-server
```

The server speaks MCP over stdio (JSON-RPC 2.0). **stdout carries JSON-RPC only**; all logging goes to stderr, so an MCP client sees a clean wire.

## Register with an MCP client

MCP servers are launched by the client, not auto-broadcast — you point the client at the launcher once. For Claude Code, commit a `.mcp.json` to the target project root so it is picked up per project:

```json
{
  "mcpServers": {
    "eclipse-jdt-test": {
      "command": "/absolute/path/to/eclipse-jdt-test-mcp/mcp-server/build/install/mcp-server/bin/mcp-server",
      "args": []
    }
  }
}
```

On Windows use the `mcp-server.bat` path. Or add it from the CLI:

```bash
claude mcp add eclipse-jdt-test -- /absolute/path/to/.../bin/mcp-server
```

The client launches the server with your project as its working directory, so `load_project` can discover the project with no arguments.

## Tools

Three tools. The usual loop is `load_project` once, then `compile` → `run_test` per edit.

### load_project

Discover and load the Java project enclosing a path: walk up to the nearest Maven (`pom.xml`) or Gradle build file, resolve and cache the dependency classpath, and derive source roots.

| Parameter | Type | Notes |
| --- | --- | --- |
| `projectDir` | string, optional | Any path **inside** the project (a directory or a source file). Omit it to use the server's working directory. |

The nearest build marker wins, so inside a Maven multi-module build this loads the enclosing **module**. Gradle is detected but not yet resolvable (a clear error is returned).

```json
{ "name": "load_project", "arguments": {} }
```

### compile

Compile the given Java files with ECJ against the loaded project's classpath, write the bytecode to the output dirs (main → `target/classes`, test → `target/test-classes`), and return diagnostics. **It also recompiles the project files that depend on the changed types**, so an incompatible API change surfaces here instead of as a stale-bytecode surprise at `run_test`.

| Parameter | Type | Notes |
| --- | --- | --- |
| `files` | array of string, required | Absolute paths of `.java` files you changed |

```json
{ "name": "compile", "arguments": { "files": ["/abs/src/main/java/demo/PriceService.java"] } }
```

### run_test

Run one JUnit 5 test class, or a single method, against the loaded project's test classpath. Reuses a warm JVM for fast reruns, and hot-swaps edited method bodies into it (falling back to a cold JVM if the warm one is unavailable). A failure reports the exception and the user-code `file:line` frames beneath it.

| Parameter | Type | Notes |
| --- | --- | --- |
| `testClass` | string, required | Fully qualified test class, e.g. `demo.PriceServiceTest` |
| `testMethod` | string, optional | Run just one method |

```json
{ "name": "run_test", "arguments": { "testClass": "demo.PriceServiceTest", "testMethod": "priceScales" } }
```

A hot-swapped rerun is marked in the output, e.g. `PASS: ... [hotswap: 1 class(es)]`.

## Status

Working and tested:

- Maven classpath resolve, cached by `pom.xml` hash (Maven out of the edit loop)
- Project auto-discovery (walk up, detect Maven/Gradle)
- ECJ compile-to-disk with full debug info (`-g`), routed main vs test
- Dependent recompilation (fixed-point reference scan)
- Warm reused test JVM with in-place `redefineClasses` hotswap (Flavor B), fresh-loader fallback on structural change
- Test failures with `file:line`
- Attach-and-hotswap a separately running app via JDI (Flavor A) — proven in an engine demo test, not yet an MCP tool

Not yet:

- Gradle classpath resolve
- Precise reverse dependency index (removes the per-compile source scan)
- Code coverage
- LSP adapter (`ProjectDiscovery` is the reusable workspace seam)

## Testing

```bash
# Linux/macOS
./gradlew build

# Windows
gradlew.bat build
```

This runs unit tests plus an end-to-end MCP stdio integration test that drives the real JSON-RPC wire. Some engine demo tests need the sample project compiled first (`mvn -f samples/sample-maven/pom.xml test-compile`); they skip themselves otherwise.

## License

MIT
