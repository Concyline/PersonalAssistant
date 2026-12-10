import { defaultTelegramAuth, telegramChannel } from "eve/channels/telegram";

import {
  getTelegramResponseMode,
  isExplicitTextOrder,
  isExplicitVoiceOrder,
  setTelegramResponseMode,
} from "../../lib/response-preferences";
import { sendTelegramText } from "../../lib/telegram";
import {
  consumeTelegramMessageQuota,
  TELEGRAM_MESSAGE_LIMIT,
} from "../../lib/telegram-rate-limit";
import { ensureTelegramUserProfile } from "../../lib/user-profiles";

export default telegramChannel({
  botUsername: process.env.TELEGRAM_BOT_USERNAME,
  // uploadPolicy desabilitada desde o modelo de emergência sem visão
  // (2026-12-07); ver knowledge/integrations/telegram.md antes de reativar.
  uploadPolicy: "disabled",
  async onMessage(_ctx, message) {
    const senderId = message.from?.id;

    if (
      message.chat.type !== "private" ||
      senderId === undefined ||
      String(message.chat.id) !== String(senderId) ||
      message.from?.isBot
    ) {
      return null;
    }

    const userId = String(senderId);
    const chatId = String(message.chat.id);
    const messageText = [message.text, message.caption]
      .filter((part): part is string => typeof part === "string")
      .join("\n");
    const defaultAuth = defaultTelegramAuth(message);
    if (!defaultAuth) return null;

    try {
      const withinQuota = await consumeTelegramMessageQuota(userId);
      if (!withinQuota) {
        try {
          await sendTelegramText(
            chatId,
            `Limite de ${TELEGRAM_MESSAGE_LIMIT} mensagens por minuto atingido. Aguarde um pouco e tente novamente.`,
          );
        } catch (error) {
          console.error(
            "[telegram] falha ao avisar sobre o limite de mensagens:",
            error instanceof Error ? error.message : error,
          );
        }
        return null;
      }
    } catch (error) {
      console.error(
        "[telegram] falha ao verificar o limite de mensagens:",
        error instanceof Error ? error.message : error,
      );
      return null;
    }

    let profileContext: string;
    let profileReady = false;
    try {
      const profile = await ensureTelegramUserProfile(userId, chatId);
      profileReady = true;
      const identityCommand = /^\/identidade(?:@\w+)?(?:\s+(.+))?$/i.exec(
        messageText.trim(),
      );

      if (profile.preferred_name === null) {
        profileContext =
          "Este usuário ainda não concluiu o cadastro. Pergunte como gostaria de ser chamado(a). Se a mensagem atual já informa claramente o nome preferido, salve-o com update_identity; não execute outras ferramentas antes de salvar o nome. Depois, retome qualquer pedido que veio junto na mensagem.";
      } else if (identityCommand) {
        profileContext = identityCommand[1]?.trim()
          ? `A pessoa pediu para editar como é chamada e informou o novo nome: "${identityCommand[1].trim()}". Salve esse nome com update_identity.`
          : "A pessoa pediu para editar como é chamada. Pergunte qual nome prefere agora e salve a resposta com update_identity.";
      } else {
        profileContext = `A pessoa prefere ser chamada de ${profile.preferred_name}. Use esse nome naturalmente e só o altere mediante pedido explícito.`;
      }
    } catch (error) {
      console.error(
        "[telegram] falha ao registrar o usuário:",
        error instanceof Error ? error.message : error,
      );
      profileContext =
        "Não foi possível salvar o cadastro agora. Informe isso com clareza, peça para tentar novamente e não execute ferramentas que leem ou alteram dados.";
    }

    let responseMode: "text" | "voice" = "text";

    try {
      if (isExplicitTextOrder(messageText)) {
        await setTelegramResponseMode(userId, "text");
      } else if (isExplicitVoiceOrder(messageText)) {
        await setTelegramResponseMode(userId, "voice");
      }
      responseMode = await getTelegramResponseMode(userId);
    } catch {
      // Fail closed: a database error must never activate voice output.
      responseMode = "text";
    }

    return {
      auth: {
        ...defaultAuth,
        attributes: {
          ...defaultAuth.attributes,
          tenant_id: userId,
          profile_ready: String(profileReady),
        },
      },
      context: [
        profileContext,
        responseMode === "voice"
          ? "Modo de resposta atual do Telegram: voz. Responda todas as mensagens com send_voice_reply até a pessoa ordenar explicitamente o retorno ao texto."
          : "Modo de resposta atual do Telegram: texto. Só ative voz se a pessoa ordenar explicitamente.",
      ],
    };
  },
});
