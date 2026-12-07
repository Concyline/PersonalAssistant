import { defineTool, type ToolContext } from "eve/tools";
import { z } from "zod";

import {
  isExplicitTextOrder,
  latestUserText,
  setTelegramResponseMode,
} from "../../lib/response-preferences";
import { tenantIdFromContext } from "../tenant";

async function authorizedTelegramUser(ctx: ToolContext): Promise<string> {
  if (ctx.channel.kind !== "channel:telegram") {
    throw new Error("O modo de resposta só pode ser alterado no Telegram.");
  }

  const { chatType, triggeringUserId } = ctx.channel.metadata;
  if (chatType !== "private" || typeof triggeringUserId !== "string") {
    throw new Error("A alteração do modo está restrita ao chat privado autorizado.");
  }

  if ((await tenantIdFromContext(ctx)) !== triggeringUserId) {
    throw new Error("A identidade da conversa não corresponde ao remetente.");
  }

  return triggeringUserId;
}

export default defineTool({
  description:
    "Confirma o retorno das respostas do Telegram para texto. Use somente quando a pessoa pedir explicitamente para desativar o modo de voz; depois, responda normalmente por escrito.",
  availableInSubagents: false,
  label: {
    start: () => "Voltando para respostas em texto",
    complete: () => "Modo de texto ativado",
  },
  inputSchema: z.object({}),
  outputSchema: z.object({ mode: z.literal("text") }),
  async execute(_input, ctx) {
    if (!isExplicitTextOrder(latestUserText(ctx.messages))) {
      throw new Error(
        "Só volte para texto quando a mensagem mais recente pedir isso explicitamente.",
      );
    }

    const userId = await authorizedTelegramUser(ctx);
    await setTelegramResponseMode(userId, "text");
    return { mode: "text" as const };
  },
});
