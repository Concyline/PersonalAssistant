import { getDb } from "./db";
import { nowIso } from "./time";

export type TelegramResponseMode = "text" | "voice";

export function isExplicitVoiceOrder(text: string): boolean {
  const normalized = normalize(text);
  if (!normalized) return false;

  if (/^\/(?:audio|voz)(?:@\w+)?(?:\s|$)/.test(normalized)) return true;
  const unquoted = normalized.replace(/(["“]).*?["”]|(['‘]).*?['’]/g, " ");

  const directRequest =
    /\b(?:responda|responde|fale|fala|diga|diz|mande|manda|envie|envia)\b.{0,50}\b(?:em|por|com)\s+(?:audio|voz)\b/;
  const sendAudio =
    /\b(?:manda|mande|envia|envie)\b.{0,30}\b(?:um\s+)?(?:audio|voz)\b/;
  const politeRequest =
    /\b(?:pode|quero|gostaria|prefiro)\b.{0,50}\b(?:responder|falar|dizer|mandar|enviar)\b.{0,50}\b(?:em|por|com)\s+(?:audio|voz)\b/;
  const requestedResponse =
    /\b(?:quero|gostaria|prefiro)\b.{0,40}\b(?:resposta|retorno)\b.{0,40}\b(?:em|por|com)\s+(?:audio|voz)\b/;
  const metaQuestion =
    /\b(?:como|qual|quais|porque|por que|o que|explique|explica|defina|descreva|ensine)\b.{0,80}\b(?:significa|quer dizer|pedir|solicitar|responder|responda|responde|falar|fale|fala|audio|voz|frase|expressao)\b/;
  const capabilityQuestion =
    /^(?:voce|tu|zaia|a zaia|o agente)\s+(?:responde|fala|diz|manda|envia)\b/;

  return unquoted.split(/[\n.!?;,:]+/).some((clause) => {
    const normalizedClause = clause.trim();
    if (!normalizedClause) return false;
    if (/\b(?:nao|nunca|sem|dispenso)\b/.test(clause)) return false;
    if (metaQuestion.test(clause)) return false;
    if (capabilityQuestion.test(normalizedClause)) return false;

    return (
      directRequest.test(clause) ||
      sendAudio.test(clause) ||
      politeRequest.test(clause) ||
      requestedResponse.test(clause)
    );
  });
}

export function isExplicitTextOrder(text: string): boolean {
  const normalized = normalize(text);
  if (!normalized) return false;
  if (/^\/(?:texto|text)(?:@\w+)?(?:\s|$)/.test(normalized)) return true;
  const unquoted = normalized.replace(/(["“]).*?["”]|(['‘]).*?['’]/g, " ");

  const directTextRequest =
    /\b(?:responda|responde|fale|fala|escreva|escreve|diga|diz|mande|manda|envie|envia)\b.{0,60}\b(?:em\s+texto|por\s+escrito|em\s+texto\s+escrito)\b/;
  const switchBack =
    /\b(?:volte|volta|retorne|retorna|mude|muda|troque|troca)\b.{0,45}\b(?:para|ao|pro|pra)\s+(?:o\s+)?texto\b/;
  const switchBackToWriting =
    /\b(?:volte|volta|retorne|retorna)\b.{0,40}\b(?:a escrever|a digitar|por escrito)\b/;
  const stopVoice =
    /\b(?:desative|desativa|desligue|desliga|pare|para|dispenso)\b.{0,45}\b(?:modo de voz|voz|audio)\b/;
  const rejectVoice =
    /\b(?:nao quero mais|nao precisa mais|nao envie mais|nao mande mais|nao responda mais|nao fale mais)\b.{0,45}\b(?:audio|voz)\b/;
  const negatedVoiceRequest =
    /\bnao\b.{0,30}\b(?:responda|responde|fale|fala|mande|manda|envie|envia|use|utilize)\b.{0,50}\b(?:audio|voz)\b/;
  const noAudioOrder =
    /\b(?:quero|prefiro|responda|responde|fale|fala|mande|manda|envie|envia)\b.{0,40}\bsem\s+(?:audio|voz)\b/;
  const noAudioAlone =
    /^\s*(?:por favor[, ]*)?sem\s+(?:audio|voz)(?:\s+por favor)?\s*$/;
  const enoughVoice = /\bchega de\s+(?:audio|voz)\b/;
  const requestedTextOnly =
    /\b(?:quero|prefiro)\b.{0,40}\b(?:so|somente|apenas)\s+(?:em\s+)?texto\b/;
  const textOnlyAlone =
    /^\s*(?:por favor[, ]*)?(?:so|somente|apenas)\s+(?:em\s+)?texto\b/;
  const metaQuestion =
    /\b(?:como|qual|quais|o que|explique|explica|ensine|significa|quer dizer)\b.{0,80}\b(?:voltar|volte|texto|escrito|voz|audio|modo)\b/;

  return unquoted.split(/[\n.!?;,:]+/).some((clause) => {
    if (!clause.trim() || metaQuestion.test(clause)) return false;
    return (
      directTextRequest.test(clause) ||
      switchBack.test(clause) ||
      switchBackToWriting.test(clause) ||
      stopVoice.test(clause) ||
      rejectVoice.test(clause) ||
      negatedVoiceRequest.test(clause) ||
      noAudioOrder.test(clause) ||
      noAudioAlone.test(clause) ||
      enoughVoice.test(clause) ||
      requestedTextOnly.test(clause) ||
      textOnlyAlone.test(clause)
    );
  });
}

export function latestUserText(
  messages: readonly { readonly role: string; readonly content: unknown }[],
): string {
  for (let index = messages.length - 1; index >= 0; index -= 1) {
    const message = messages[index];
    if (message.role !== "user") continue;
    return textContent(message.content);
  }
  return "";
}

export async function getTelegramResponseMode(
  telegramUserId: string,
): Promise<TelegramResponseMode> {
  const result = await getDb().execute({
    sql: "SELECT response_mode FROM telegram_preferences WHERE telegram_user_id = ?",
    args: [telegramUserId],
  });

  return result.rows[0]?.response_mode === "voice" ? "voice" : "text";
}

export async function setTelegramResponseMode(
  telegramUserId: string,
  mode: TelegramResponseMode,
): Promise<void> {
  if (!telegramUserId.trim()) {
    throw new Error("Não foi possível identificar o usuário do Telegram.");
  }

  await getDb().execute({
    sql: `
      INSERT INTO telegram_preferences (telegram_user_id, response_mode, updated_at)
      VALUES (?, ?, ?)
      ON CONFLICT(telegram_user_id) DO UPDATE SET
        response_mode = excluded.response_mode,
        updated_at = excluded.updated_at
    `,
    args: [telegramUserId, mode, nowIso()],
  });
}

function normalize(text: string): string {
  return text
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .toLocaleLowerCase("pt-BR")
    .trim();
}

function textContent(content: unknown): string {
  if (typeof content === "string") return content;
  if (!Array.isArray(content)) return "";

  return content
    .flatMap((part) => {
      if (typeof part !== "object" || part === null) return [];
      const candidate = part as { type?: unknown; text?: unknown };
      return candidate.type === "text" && typeof candidate.text === "string"
        ? [candidate.text]
        : [];
    })
    .join("\n");
}
