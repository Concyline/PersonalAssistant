import { defineTool, type ToolContext } from "eve/tools";
import { z } from "zod";

import {
  getTelegramResponseMode,
  isExplicitTextOrder,
  latestUserText,
} from "../../lib/response-preferences";
import { sendTelegramVoice } from "../../lib/telegram";
import { tenantIdFromContext } from "../tenant";

const GEMINI_API_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
const GEMINI_TTS_MODEL = "gemini-3.8-flash-tts";
const MAX_RESPONSE_TEXT_CHARS = 4_000;
const VOICE_LOOKUP_TIMEOUT_MS = 10_000;
const SYNTHESIS_TIMEOUT_MS = 25_000;

let cachedFemalePtBrVoice: string | undefined;

async function getTelegramTarget(ctx: ToolContext): Promise<{
  chatId: string;
  userId: string;
}> {
  if (ctx.channel.kind !== "channel:telegram") {
    throw new Error("A resposta em áudio só pode ser enviada pelo Telegram.");
  }

  const { chatId, chatType, triggeringUserId } = ctx.channel.metadata;
  if (
    typeof chatId !== "string" ||
    typeof triggeringUserId !== "string" ||
    chatType !== "private"
  ) {
    throw new Error("O envio de áudio está restrito à conversa privada autorizada.");
  }

  if ((await tenantIdFromContext(ctx)) !== triggeringUserId) {
    throw new Error("A identidade da conversa não corresponde ao remetente.");
  }

  return { chatId, userId: triggeringUserId };
}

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

export default defineTool({
  description:
    "Envia a resposta final como uma mensagem de voz feminina em português brasileiro. Use em todas as respostas enquanto o modo de voz do Telegram estiver ativo; ele só volta para texto quando a pessoa ordenar isso explicitamente. O envio bem-sucedido encerra o turno sem duplicar a resposta em texto.",
  availableInSubagents: false,
  endsTurn: true,
  label: {
    start: () => "Preparando resposta em áudio",
    complete: () => "Resposta em áudio enviada",
  },
  inputSchema: z.object({
    text: z
      .string()
      .trim()
      .min(1)
      .max(MAX_RESPONSE_TEXT_CHARS)
      .describe("Resposta curta, natural e pronta para ser falada; sem emojis ou formatação Markdown."),
  }),
  outputSchema: z.object({ sent: z.literal(true) }),
  async execute({ text }, ctx) {
    const userText = latestUserText(ctx.messages);
    if (isExplicitTextOrder(userText)) {
      throw new Error("A mensagem atual pede resposta em texto, não em áudio.");
    }

    const { chatId, userId } = await getTelegramTarget(ctx);
    if ((await getTelegramResponseMode(userId)) !== "voice") {
      throw new Error(
        "O modo de voz está desativado. Só envie áudio após uma ordem explícita da pessoa.",
      );
    }

    const spokenText = speechText(text);
    if (!spokenText) {
      throw new Error("Não há texto adequado para converter em voz.");
    }

    const audio = await synthesizeSpeech(spokenText, ctx.abortSignal);
    await sendTelegramVoice(chatId, audio, ctx.abortSignal);

    return { sent: true as const };
  },
});
