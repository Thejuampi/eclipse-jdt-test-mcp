rootProject.name = "eclipse-jdt-test-mcp"

// Clean-redesign module layout. See plan:
// ~/.claude/plans/hace-mucho-tiempo-habia-imperative-spring.md
//   :engine       UI-agnostic core (project model, compile, test, hotswap)
//   :warm-agent   -javaagent jar for the warm test JVM      (added in Phase 1)
//   :mcp-server   MCP adapter over the engine               (added in Phase 1)
//   :lsp-server   thin LSP adapter over the engine          (added in Phase 5)
include("engine")
include("warm-agent")
include("mcp-server")
