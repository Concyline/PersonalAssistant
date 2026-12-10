function getBotToken(): string {
  const token = process.env.TELEGRAM_BOT_TOKEN;

  if (!token) {
    throw new Error("TELEGRAM_BOT_TOKEN não configurado.");
  }

  return token;
}

export async function sendTelegramText(
  chatId: string,
  text: string,
): Promise<void> {
  const response = await fetch(
    `https://api.telegram.org/bot${getBotToken()}/sendMessage`,
    {
      method: "POST",
      headers: { "content-type": "application/json; charset=utf-8" },
      body: JSON.stringify({ chat_id: chatId, text }),
    },
  );

  const body = (await response.json().catch(() => null)) as
    | { ok?: boolean; description?: string }
    | null;

  if (!response.ok || !body?.ok) {
    throw new Error(
      `Telegram sendMessage falhou: ${
        body?.description ?? `HTTP ${response.status}`
      }`,
    );
  }
}

export async function sendTelegramVoice(
  chatId: string,
  audio: ArrayBuffer,
  signal?: AbortSignal,
): Promise<void> {
  const form = new FormData();
  form.append("chat_id", chatId);
  form.append(
    "voice",
    new Blob([audio], { type: "audio/mpeg" }),
    "zaia.mp3",
  );

  const requestSignal = signal
    ? AbortSignal.any([signal, AbortSignal.timeout(20_000)])
    : AbortSignal.timeout(20_000);
  const response = await fetch(
    `https://api.telegram.org/bot${getBotToken()}/sendVoice`,
    {
      method: "POST",
      body: form,
      signal: requestSignal,
    },
  );

  const body = (await response.json().catch(() => null)) as
    | { ok?: boolean; description?: string }
    | null;

  if (!response.ok || !body?.ok) {
    throw new Error(
      `Telegram sendVoice falhou: ${
        body?.description ?? `HTTP ${response.status}`
      }`,
    );
  }
}
