import { getDb } from "./db";

export const TELEGRAM_MESSAGE_LIMIT = 20;
export const TELEGRAM_MESSAGE_WINDOW_MS = 60_000;

export async function consumeTelegramMessageQuota(
  telegramUserId: string,
  now = Date.now(),
): Promise<boolean> {
  if (!/^\d+$/.test(telegramUserId)) {
    throw new Error("Não foi possível identificar o usuário do Telegram.");
  }

  if (!Number.isSafeInteger(now) || now < 0) {
    throw new Error(
      "Não foi possível verificar o limite de mensagens do Telegram.",
    );
  }

  const oldestWindowStart = now - TELEGRAM_MESSAGE_WINDOW_MS;
  // Um único UPSERT torna o incremento atômico mesmo com chamadas concorrentes.
  const result = await getDb().execute({
    sql: `INSERT INTO telegram_rate_limits
            (tenant_id, window_started_at_ms, message_count)
          VALUES (?, ?, 1)
          ON CONFLICT(tenant_id) DO UPDATE SET
            window_started_at_ms = CASE
              WHEN telegram_rate_limits.window_started_at_ms <= ?
                THEN excluded.window_started_at_ms
              ELSE telegram_rate_limits.window_started_at_ms
            END,
            message_count = CASE
              WHEN telegram_rate_limits.window_started_at_ms <= ? THEN 1
              WHEN telegram_rate_limits.message_count <= ?
                THEN telegram_rate_limits.message_count + 1
              ELSE telegram_rate_limits.message_count
            END
          RETURNING message_count`,
    args: [
      telegramUserId,
      now,
      oldestWindowStart,
      oldestWindowStart,
      TELEGRAM_MESSAGE_LIMIT,
    ],
  });

  const messageCount = Number(result.rows[0]?.message_count);
  if (!Number.isSafeInteger(messageCount) || messageCount < 1) {
    throw new Error(
      "Não foi possível verificar o limite de mensagens do Telegram.",
    );
  }

  return messageCount <= TELEGRAM_MESSAGE_LIMIT;
}
