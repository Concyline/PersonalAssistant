import { timingSafeEqual } from "node:crypto";
import { defineChannel, POST } from "eve/channels";
import { SessionNotActiveError } from "eve/sessions";

import {
  getLegacyOwnerTenantId,
  getUserProfile,
} from "../../lib/user-profiles";

const MAX_MESSAGE_CHARS = 8_000;
const MAX_IDEMPOTENCY_KEY_CHARS = 256;
const REPLY_TIMEOUT_MS = 120_000;
const CANCEL_TIMEOUT_MS = 10_000;
const GEMINI_API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
const GEMINI_TTS_MODEL = "gemini-3.8-flash-tts";
const MAX_SPEECH_CHARS = 4_000;
const VOICE_LOOKUP_TIMEOUT_MS = 10_000;
const SYNTHESIS_TIMEOUT_MS = 25_000;
const GROQ_TRANSCRIPTION_URL = "https://api.groq.com/openai/v1/audio/transcriptions";
const GROQ_MODEL = "whisper-large-v3-turbo";
const MAX_AUDIO_BASE64_CHARS = 4_000_000;
const AUDIO_TRANSCRIPTION_TIMEOUT_MS = 30_000;

let cachedFemalePtBrVoice: string | undefined;
const CONVERSATION_ID_PATTERN = /^[A-Za-z0-9][A-Za-z0-9_-]{0,127}$/;

type AndroidAuth = {
  attributes: { tenant_id: string; profile_ready: string };
  authenticator: string;
  issuer: string;
  principalId: string;
  principalType: string;
};

type ResolvedAndroidAuth =
  | { auth: AndroidAuth; profileContext: string; tenantId: string }
  | { response: Response };

function jsonError(
  status: number,
  code: string,
  error: string,
  extra: Record<string, unknown> = {},
): Response {
  return Response.json(
    { ok: false, code, error, ...extra },
    {
      status,
      headers: { "www-authenticate": 'Bearer realm="zaia-android"' },
    },
  );
}

function bearerTokenMatches(request: Request): boolean {
  const expected = process.env.ANDROID_API_KEY ?? "";
  const header = request.headers.get("authorization") ?? "";
  const received = /^Bearer\s+(.+)$/i.exec(header)?.[1]?.trim() ?? "";

  if (!expected || !received || received.length !== expected.length) {
    return false;
  }
  return timingSafeEqual(Buffer.from(received), Buffer.from(expected));
}

async function resolveAndroidAuth(
  request: Request,
): Promise<ResolvedAndroidAuth> {
  if (!process.env.ANDROID_API_KEY?.trim()) {
    console.error("[android] ANDROID_API_KEY não configurada");
    return {
      response: jsonError(
        503,
        "android_not_configured",
        "O canal Android ainda não está configurado no servidor.",
      ),
    };
  }

  if (!bearerTokenMatches(request)) {
    return { response: jsonError(401, "unauthorized", "Não autorizado.") };
  }

  let tenantId: string;
  try {
    tenantId = getLegacyOwnerTenantId();
  } catch (error) {
    console.error(
      "[android] tenant do proprietário não configurado:",
      error instanceof Error ? error.message : error,
    );
    return {
      response: jsonError(
        503,
        "android_not_configured",
        "O canal Android ainda não está vinculado à conta proprietária.",
      ),
    };
  }

  let profileContext: string;
  let profileReady = false;
  try {
    const profile = await getUserProfile(tenantId);
    profileReady = true;
    profileContext =
      profile?.preferred_name === null || profile === null
        ? "Este usuário ainda não concluiu o cadastro. Pergunte como gostaria de ser chamado(a). Se a mensagem atual já informa claramente o nome preferido, salve-o com update_identity; não execute outras ferramentas antes de salvar o nome. Depois, retome qualquer pedido que veio junto na mensagem."
        : `A pessoa prefere ser chamada de ${profile.preferred_name}. Use esse nome naturalmente e só o altere mediante pedido explícito.`;
  } catch (error) {
    console.error(
      "[android] falha ao carregar o cadastro:",
      error instanceof Error ? error.message : error,
    );
    profileContext =
      "Não foi possível carregar o cadastro agora. Informe isso com clareza, peça para tentar novamente e não execute ferramentas que leem ou alteram dados.";
  }

  return {
    auth: {
      attributes: {
        tenant_id: tenantId,
        profile_ready: String(profileReady),
      },
      authenticator: "android",
      issuer: "android",
      principalId: tenantId,
      principalType: "user",
    },
    profileContext: [
      profileContext,
      "Canal atual: app Android. Responda em texto curto, natural e pronto para ser falado quando houver voz; a síntese de voz deste canal é feita pelo servidor a partir da sua resposta — não use send_voice_reply aqui.",
    ].join("\n"),
    tenantId,
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function isTimeout(error: unknown): boolean {
  const name = (error as { name?: unknown })?.name;
  return name === "TimeoutError" || name === "AbortError";
}

// Síntese de voz do canal Android: espelha agent/tools/send_voice_reply.ts
// (mesma voz Gemini pt-BR, WAV -> MP3), duplicada aqui para este canal não
// depender da tool do Telegram. Se mudar lá, mudar aqui também.
function speechText(text: string): string {
  return text
    .replace(/```[^\n]*\n?([\s\S]*?)```/g, "$1")
    .replace(/!\[([^\]]*)\]\([^)]+\)/g, "$1")
    .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1")
    .replace(/`([^`]+)`/g, "$1")
    .replace(/^\s{0,3}#{1,6}\s*/gm, "")
    .replace(/^\s*(?:[-*+]\s+|\d+[.)]\s+)/gm, "")
    .replace(/[>*_~]/g, " ")
    // Emoji sai da fala (a legenda continua com o desenho; o TTS lia o nome deles).
    .replace(/\p{Extended_Pictographic}/gu, "")
    .replace(/[\uFE0F\u200D\u20E3]/g, "")
    .replace(/[\u{1F1E6}-\u{1F1FF}]/gu, "")
    .replace(/\s+/g, " ")
    .trim();
}

async function femalePtBrVoice(
  apiKey: string,
  abortSignal: AbortSignal,
): Promise<string> {
  if (cachedFemalePtBrVoice) return cachedFemalePtBrVoice;

  const params = new URLSearchParams({
    language_code: "pt-BR",
    gender: "female",
    type: "prebuilt",
    page_size: "100",
  });
  const response = await fetch(
    `${GEMINI_API_BASE_URL}/voices?${params.toString()}`,
    {
      headers: { "x-goog-api-key": apiKey },
      signal: AbortSignal.any([
        abortSignal,
        AbortSignal.timeout(VOICE_LOOKUP_TIMEOUT_MS),
      ]),
    },
  );
  if (!response.ok) {
    throw new Error(
      `Não consegui consultar as vozes pt-BR do Gemini (HTTP ${response.status}).`,
    );
  }

  const payload = (await response.json()) as {
    voices?: Array<{
      id?: string;
      type?: string;
      gender?: string;
      language_code?: string;
    }>;
  };
  const voice = payload.voices?.find(
    (candidate) => {
      const gender = candidate.gender?.toLowerCase();
      const languageCode = candidate.language_code?.toLowerCase();
      return (
        typeof candidate.id === "string" &&
        candidate.type === "prebuilt" &&
        (!gender || gender === "female") &&
        (!languageCode || languageCode === "pt-br")
      );
    },
  );

  if (!voice?.id) {
    throw new Error("O Gemini não retornou uma voz feminina pré-criada em pt-BR.");
  }

  cachedFemalePtBrVoice = voice.id;
  return voice.id;
}

function extractWavBase64(payload: unknown): string {
  if (typeof payload !== "object" || payload === null) {
    throw new Error("O Gemini TTS retornou uma resposta inválida.");
  }

  const steps = (payload as { steps?: unknown }).steps;
  if (Array.isArray(steps)) {
    for (const step of steps) {
      if (typeof step !== "object" || step === null) continue;
      const candidateStep = step as { type?: unknown; content?: unknown };
      if (candidateStep.type !== "model_output" || !Array.isArray(candidateStep.content)) {
        continue;
      }

      for (const part of candidateStep.content) {
        if (typeof part !== "object" || part === null) continue;
        const candidatePart = part as { type?: unknown; data?: unknown };
        if (candidatePart.type === "audio" && typeof candidatePart.data === "string") {
          return candidatePart.data;
        }
      }
    }
  }

  throw new Error("O Gemini TTS não retornou o áudio.");
}

function parsePcmWav(wav: Buffer): {
  sampleRate: number;
  samples: Float32Array;
} {
  if (
    wav.length < 44 ||
    wav.toString("ascii", 0, 4) !== "RIFF" ||
    wav.toString("ascii", 8, 12) !== "WAVE"
  ) {
    throw new Error("O Gemini TTS não retornou um WAV válido.");
  }

  let audioFormat = 0;
  let channels = 0;
  let sampleRate = 0;
  let bitsPerSample = 0;
  let dataOffset = -1;
  let dataLength = 0;

  for (let offset = 12; offset + 8 <= wav.length; ) {
    const chunkId = wav.toString("ascii", offset, offset + 4);
    const chunkLength = wav.readUInt32LE(offset + 4);
    const chunkOffset = offset + 8;
    const chunkEnd = chunkOffset + chunkLength;
    if (chunkEnd > wav.length) {
      throw new Error("O WAV retornado pelo Gemini está incompleto.");
    }

    if (chunkId === "fmt ") {
      if (chunkLength < 16) {
        throw new Error("O WAV retornado pelo Gemini tem um cabeçalho inválido.");
      }
      audioFormat = wav.readUInt16LE(chunkOffset);
      channels = wav.readUInt16LE(chunkOffset + 2);
      sampleRate = wav.readUInt32LE(chunkOffset + 4);
      bitsPerSample = wav.readUInt16LE(chunkOffset + 14);
    } else if (chunkId === "data") {
      dataOffset = chunkOffset;
      dataLength = chunkLength;
    }

    offset = chunkEnd + (chunkLength % 2);
  }

  if (
    audioFormat !== 1 ||
    bitsPerSample !== 16 ||
    (channels !== 1 && channels !== 2) ||
    !sampleRate ||
    dataOffset < 0 ||
    !dataLength
  ) {
    throw new Error("O WAV do Gemini não está em PCM de 16 bits compatível.");
  }

  const bytesPerFrame = channels * 2;
  const frameCount = Math.floor(dataLength / bytesPerFrame);
  const samples = new Float32Array(frameCount);
  for (let frame = 0; frame < frameCount; frame += 1) {
    const frameOffset = dataOffset + frame * bytesPerFrame;
    const left = wav.readInt16LE(frameOffset) / 32_768;
    const right =
      channels === 2 ? wav.readInt16LE(frameOffset + 2) / 32_768 : left;
    samples[frame] = (left + right) / 2;
  }

  return { sampleRate, samples };
}

async function wavToMp3(wav: Buffer): Promise<ArrayBuffer> {
  const { sampleRate, samples } = parsePcmWav(wav);
  const { default: createMp3Encoder } = await import("@audio/encode-mp3");
  const encoder = await createMp3Encoder({
    sampleRate,
    channels: 1,
    bitrate: 64,
  });

  try {
    const first = encoder.encode([samples]);
    const tail = encoder.flush();
    const totalLength = first.length + tail.length;
    const mp3 = new Uint8Array(totalLength);
    mp3.set(first);
    mp3.set(tail, first.length);

    const header = encoder.head?.();
    if (header?.length && header.length <= mp3.length) {
      mp3.set(header, 0);
    }

    return mp3.buffer;
  } finally {
    encoder.free();
  }
}

/* Transcricao do audio gravado no tablet (o gravador proprio envia WAV):
 * mesmo caminho do Telegram (Whisper na Groq), duplicado aqui para o canal
 * Android nao depender da rota do Telegram. */
function androidAudioUploadFormat(mimeType: string): { filename: string; contentType: string } {
  const mime = mimeType.toLowerCase();
  if (mime.includes("ogg") || mime.includes("opus")) return { filename: "audio.ogg", contentType: "audio/ogg" };
  if (mime.includes("mpeg") || mime.includes("mp3")) return { filename: "audio.mp3", contentType: "audio/mpeg" };
  if (mime.includes("mp4") || mime.includes("m4a") || mime.includes("aac")) return { filename: "audio.m4a", contentType: "audio/mp4" };
  if (mime.includes("webm")) return { filename: "audio.webm", contentType: "audio/webm" };
  if (mime.includes("flac")) return { filename: "audio.flac", contentType: "audio/flac" };
  return { filename: "audio.wav", contentType: "audio/wav" };
}

async function transcribeAndroidAudio(bytes: Buffer, mimeType: string): Promise<string> {
  const apiKey = process.env.GROQ_API_KEY;
  if (!apiKey) throw new Error("GROQ_API_KEY não configurada");

  const upload = androidAudioUploadFormat(mimeType);
  const form = new FormData();
  form.append("model", GROQ_MODEL);
  form.append("language", "pt");
  form.append("response_format", "json");
  form.append("temperature", "0");
  form.append("file", new Blob([new Uint8Array(bytes)], { type: upload.contentType }), upload.filename);

  const response = await fetch(GROQ_TRANSCRIPTION_URL, {
    method: "POST",
    headers: { Authorization: `Bearer ${apiKey}` },
    body: form,
    signal: AbortSignal.timeout(AUDIO_TRANSCRIPTION_TIMEOUT_MS),
  });
  const payload = (await response.json().catch(() => ({}))) as {
    text?: string;
    error?: { message?: string };
  };
  if (!response.ok) {
    throw new Error(`Groq HTTP ${response.status}: ${payload.error?.message ?? "erro"}`);
  }
  return (payload.text ?? "").trim();
}

/* A palavra de acionamento so chama a atencao: se ela vazar para o audio
 * transcrito (cauda capturada pelo gravador), tira do inicio do comando. */
function stripWakePhrase(transcript: string): string {
  const stripped = transcript
    .replace(/^\s*(?:ei\s+)?(?:zaia|zaya|saia|escuta|escute)\b[\s,:.-]*/i, "")
    .trim();
  return stripped || transcript.trim();
}

async function synthesizeSpeech(
  text: string,
  abortSignal: AbortSignal,
): Promise<ArrayBuffer> {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    throw new Error(
      "A síntese de voz não está configurada. Defina GEMINI_API_KEY.",
    );
  }

  const voice = await femalePtBrVoice(apiKey, abortSignal);
  const response = await fetch(
    `${GEMINI_API_BASE_URL}/interactions`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": apiKey,
      },
      body: JSON.stringify({
        model: GEMINI_TTS_MODEL,
        input: [
          {
            type: "user_input",
            content: [
              {
                type: "text",
                text,
                annotations: [
                  {
                    type: "speech_metadata",
                    style: "warm, friendly, and conversational",
                  },
                ],
              },
            ],
          },
        ],
        response_format: {
          type: "audio",
          mime_type: "audio/wav",
          sample_rate: 24_000,
        },
        generation_config: {
          speech_config: [{ voice }],
        },
      }),
      signal: AbortSignal.any([
        abortSignal,
        AbortSignal.timeout(SYNTHESIS_TIMEOUT_MS),
      ]),
    },
  );

  if (!response.ok) {
    throw new Error(
      `A síntese de voz falhou (HTTP ${response.status}). Confira a chave e os limites gratuitos do Gemini.`,
    );
  }

  const wavBase64 = extractWavBase64(await response.json());
  return wavToMp3(Buffer.from(wavBase64, "base64"));
}

export default defineChannel({
  turnPolicy: "queue",
  audience: () => "private",
  routes: [
    POST("/android/messages", async (request, { from }) => {
      const resolved = await resolveAndroidAuth(request);
      if ("response" in resolved) return resolved.response;

      let body: unknown;
      try {
        body = await request.json();
      } catch {
        return jsonError(400, "invalid_request", "Corpo JSON inválido.");
      }
      if (!isRecord(body)) {
        return jsonError(400, "invalid_request", "Corpo JSON inválido.");
      }

      const { conversationId, message, idempotencyKey, voice, audioBase64, audioMimeType } = body;
      if (
        typeof conversationId !== "string" ||
        !CONVERSATION_ID_PATTERN.test(conversationId)
      ) {
        return jsonError(
          400,
          "invalid_request",
          "conversationId inválido. Gere um UUID por conversa e reutilize o mesmo ID nas mensagens seguintes.",
        );
      }
      const hasAudio =
        typeof audioBase64 === "string" && audioBase64.length > 0;
      if (
        audioBase64 !== undefined &&
        (typeof audioBase64 !== "string" ||
          audioBase64.length > MAX_AUDIO_BASE64_CHARS)
      ) {
        return jsonError(
          400,
          "invalid_request",
          "audioBase64 inválido ou grande demais para um comando de voz.",
        );
      }
      if (
        audioMimeType !== undefined &&
        typeof audioMimeType !== "string"
      ) {
        return jsonError(
          400,
          "invalid_request",
          "audioMimeType deve ser texto quando informado.",
        );
      }
      if (
        !hasAudio &&
        (typeof message !== "string" ||
          !message.trim() ||
          message.length > MAX_MESSAGE_CHARS)
      ) {
        return jsonError(
          400,
          "invalid_request",
          `message deve ser um texto não vazio de até ${MAX_MESSAGE_CHARS} caracteres, ou informe audioBase64.`,
        );
      }

      let messageText = typeof message === "string" ? message.trim() : "";
      let transcript: string | undefined;
      if (hasAudio) {
        const audioBytes = Buffer.from(audioBase64 as string, "base64");
        if (audioBytes.length < 44) {
          return jsonError(
            400,
            "invalid_request",
            "audioBase64 curto demais para ser um comando de voz.",
            { conversationId },
          );
        }
        try {
          transcript = stripWakePhrase(
            await transcribeAndroidAudio(
              audioBytes,
              typeof audioMimeType === "string" ? audioMimeType : "audio/wav",
            ),
          );
        } catch (error) {
          console.error(
            "[android] falha ao transcrever audio:",
            error instanceof Error ? error.message : error,
          );
          return jsonError(
            502,
            "audio_transcription_failed",
            "Não consegui transcrever seu áudio agora. Tente de novo em instantes.",
            { conversationId },
          );
        }
        if (!transcript) {
          return jsonError(
            422,
            "audio_unintelligible",
            "Não consegui entender o áudio. Pode repetir?",
            { conversationId },
          );
        }
        messageText = transcript;
        // Rede de seguranca: se o "parar" escapou do detector local, nao
        // roda turno — so devolve a confirmacao curta para o app retomar.
        if (/^parar$/i.test(messageText)) {
          return Response.json({
            ok: true,
            conversationId,
            outcome: "stopped",
            reply: "Entendido, parei.",
            interactions: [],
            transcript,
          });
        }
      }
      if (
        idempotencyKey !== undefined &&
        (typeof idempotencyKey !== "string" ||
          !idempotencyKey ||
          idempotencyKey.length > MAX_IDEMPOTENCY_KEY_CHARS)
      ) {
        return jsonError(
          400,
          "invalid_request",
          "idempotencyKey deve ter de 1 a 256 caracteres.",
        );
      }

      if (voice !== undefined && typeof voice !== "boolean") {
        return jsonError(
          400,
          "invalid_request",
          "voice deve ser boolean quando informado.",
        );
      }

      const address = `android:${resolved.tenantId}:${conversationId}`;
      let delivery;
      try {
        delivery = await from(address).send(messageText, {
          auth: resolved.auth,
          context: [resolved.profileContext],
          ...(idempotencyKey
            ? { idempotencyKey: `android:${idempotencyKey}` }
            : {}),
        });
      } catch (error) {
        console.error(
          "[android] falha ao enviar ao agente:",
          error instanceof Error ? error.message : error,
        );
        return jsonError(
          502,
          "agent_unavailable",
          "Não foi possível enviar a mensagem à ZaIA agora. Tente de novo em instantes.",
          { conversationId },
        );
      }

      try {
        const result = await delivery.result({
          signal: AbortSignal.timeout(REPLY_TIMEOUT_MS),
        });

        if (result.status === "failed") {
          console.error("[android] turno falhou", result.error);
          return jsonError(
            502,
            "turn_failed",
            "A ZaIA falhou ao responder agora. Tente de novo em instantes.",
            {
              conversationId,
              sessionId: result.sessionId,
              deliveryId: result.deliveryId,
            },
          );
        }

        const replyText = result.reply ?? "";
        let audio: { mimeType: string; dataBase64: string } | undefined;
        let audioError: string | undefined;
        const awaitingInput = (result.interactions?.length ?? 0) > 0;
        if (voice && replyText.trim() && !awaitingInput) {
          try {
            const spoken = speechText(replyText).slice(0, MAX_SPEECH_CHARS);
            if (spoken) {
              const mp3 = await synthesizeSpeech(
                spoken,
                AbortSignal.timeout(SYNTHESIS_TIMEOUT_MS),
              );
              audio = {
                mimeType: "audio/mpeg",
                dataBase64: Buffer.from(mp3).toString("base64"),
              };
            }
          } catch (error) {
            console.error(
              "[android] síntese de voz falhou:",
              error instanceof Error ? error.message : error,
            );
            audioError = "voice_synthesis_failed";
          }
        }

        return Response.json({
          ok: true,
          conversationId,
          sessionId: result.sessionId,
          deliveryId: result.deliveryId,
          outcome: result.outcome,
          reply: replyText,
          interactions: result.interactions,
          ...(transcript ? { transcript } : {}),
          ...(voice ? { voice: true } : {}),
          ...(audio ? { audio } : {}),
          ...(audioError ? { audioError } : {}),
        });
      } catch (error) {
        if (isTimeout(error)) {
          return jsonError(
            504,
            "turn_timeout",
            "A ZaIA demorou mais de 120 segundos para responder. A conversa foi preservada; envie a próxima mensagem nela ou cancele o turno em andamento.",
            {
              conversationId,
              sessionId: delivery.sessionId,
              deliveryId: delivery.deliveryId,
            },
          );
        }
        console.error(
          "[android] falha ao aguardar resposta:",
          error instanceof Error ? error.message : error,
        );
        return jsonError(
          502,
          "agent_unavailable",
          "Não foi possível concluir a resposta agora. Tente de novo em instantes.",
          {
            conversationId,
            sessionId: delivery.sessionId,
            deliveryId: delivery.deliveryId,
          },
        );
      }
    }),

    POST(
      "/android/conversations/:conversationId/cancel",
      async (request, { from, params }) => {
        const resolved = await resolveAndroidAuth(request);
        if ("response" in resolved) return resolved.response;

        const conversationId = params.conversationId;
        if (!conversationId || !CONVERSATION_ID_PATTERN.test(conversationId)) {
          return jsonError(400, "invalid_request", "conversationId inválido.");
        }

        const address = `android:${resolved.tenantId}:${conversationId}`;
        try {
          const delivery = await from(address).cancel();
          const result = await delivery.result({
            signal: AbortSignal.timeout(CANCEL_TIMEOUT_MS),
          });
          return Response.json({
            ok: true,
            conversationId,
            sessionId: result.sessionId,
            outcome: result.outcome,
          });
        } catch (error) {
          if (SessionNotActiveError.is(error)) {
            return jsonError(
              404,
              "session_not_active",
              "Não há uma conversa ativa com esse conversationId.",
              { conversationId },
            );
          }
          if (isTimeout(error)) {
            return Response.json(
              {
                ok: true,
                accepted: true,
                conversationId,
                outcome: "cancelling",
              },
              { status: 202 },
            );
          }
          console.error(
            "[android] falha ao cancelar:",
            error instanceof Error ? error.message : error,
          );
          return jsonError(
            502,
            "agent_unavailable",
            "Não foi possível cancelar o turno agora.",
            { conversationId },
          );
        }
      },
    ),
  ],
});
