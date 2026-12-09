import { createOpenAICompatible } from "@ai-sdk/openai-compatible";
import { defineAgent, defineDynamic } from "eve";

export default defineAgent({
  // Desliga bash/read_file/write_file/edit_file/web_fetch/web_search do eve.
  // O tool `agent` é reativado explicitamente em agent/tools/agent.ts.
  defaultTools: false,
  model: defineDynamic((ctx) => ({
    model: createOpenAICompatible({
      name: "opencode-go",
      baseURL: "https://opencode.ai/inference/go/openai/v1",
      apiKey: process.env.OPENCODE_GO_API_KEY,
      headers: {
        "x-opencode-session": ctx.session.id,
        "User-Agent": "eve-agent/1.0",
      },
      includeUsage: true,
    })("deepseek-v4.1-flash"),
    modelContextWindowTokens: 1_000_000,
  })),
  reasoning: "high",
});

// modelo anterior (iceman, emergência) — mantido comentado para restauração futura
// })("iceman-contributor-free"),
// reasoning: "xhigh",