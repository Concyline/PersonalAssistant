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
      "Canal atual: app Android. Responda sempre em texto neste canal; não use send_voice_reply aqui.",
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

      const { conversationId, message, idempotencyKey } = body;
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
      if (
        typeof message !== "string" ||
        !message.trim() ||
        message.length > MAX_MESSAGE_CHARS
      ) {
        return jsonError(
          400,
          "invalid_request",
          `message deve ser um texto não vazio de até ${MAX_MESSAGE_CHARS} caracteres.`,
        );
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

      const address = `android:${resolved.tenantId}:${conversationId}`;
      let delivery;
      try {
        delivery = await from(address).send(message, {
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

        return Response.json({
          ok: true,
          conversationId,
          sessionId: result.sessionId,
          deliveryId: result.deliveryId,
          outcome: result.outcome,
          reply: result.reply ?? "",
          interactions: result.interactions,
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
