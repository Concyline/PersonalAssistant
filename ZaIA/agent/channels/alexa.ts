import { defineChannel, POST } from "eve/channels";

import {
  alexaSpeech,
  isAlexaApplication,
  isAllowedAlexaUser,
  isFreshAlexaRequest,
  toVoiceText,
  verifyAlexaSignature,
  type AlexaEnvelope,
} from "../../lib/alexa";
import { getAgenda } from "../../lib/reminders";
import { createTask } from "../../lib/tasks";
import {
  getLegacyOwnerTenantId,
  getUserProfile,
} from "../../lib/user-profiles";
import {
  localDateKey,
  localDayLabel,
  localLabel,
  localTimeLabel,
  nowIso,
} from "../../lib/time";
import { parseVoiceSchedule } from "../../lib/voice-schedule";

const REPLY_TIMEOUT_MS = 7000;
const MAX_VOICE_CHARS = 600;

const REPROMPT = "O que você quer saber?";
const UNAUTHORIZED = "Este dispositivo não está autorizado.";
const UNAVAILABLE = "Tive um problema para responder agora. Tente de novo em instantes.";
const SLOW = "Isso está demorando mais que o normal. Tente de novo em instantes.";

function dateKeyFromSlot(value: string | undefined): string | null {
  if (!value) return null;
  return /^\d{4}-\d{2}-\d{2}$/.test(value) ? value : null;
}

function dayLabel(dateKey: string): string {
  const today = localDateKey(nowIso());
  if (dateKey === today) return "hoje";

  const tomorrow = localDateKey(new Date(Date.now() + 86_400_000).toISOString());
  if (dateKey === tomorrow) return "amanhã";

  return localDayLabel(dateKey);
}

async function agendaDayVoice(
  tenantId: string,
  dateKey: string,
): Promise<string> {
  const agenda = await getAgenda(tenantId, dateKey, dateKey);
  const tasks = agenda.days.flatMap((day) => day.tasks);
  const label = dayLabel(dateKey);

  if (tasks.length === 0) {
    return `Não há tarefas ou compromissos para ${label}.`;
  }

  const items = tasks.slice(0, 5).map((task) => {
    const time = task.due_at ? localTimeLabel(task.due_at) : "sem horário";
    return `${task.title}, ${time}`;
  });

  const rest = tasks.length > 5 ? ` E mais ${tasks.length - 5}.` : "";
  return `Para ${label}: ${items.join("; ")}.${rest}`;
}

function userIdOf(envelope: AlexaEnvelope): string | undefined {
  return (
    envelope.session?.user?.userId ??
    envelope.context?.System?.user?.userId
  );
}

function queryOf(envelope: AlexaEnvelope): string {
  return envelope.request.intent?.slots?.query?.value?.trim() ?? "";
}

function launch(): Response {
  return Response.json(
    alexaSpeech("Oi, eu sou a ZaIA. O que você quer saber?", false, REPROMPT),
  );
}

function help(): Response {
  return Response.json(
    alexaSpeech(
      "Eu posso consultar e organizar suas tarefas, lembretes, projetos e anotações. Pergunte, por exemplo: qual minha agenda para hoje?",
      false,
      REPROMPT,
    ),
  );
}

function stop(): Response {
  return Response.json(alexaSpeech("Até logo."));
}

function fallback(): Response {
  return Response.json(
    alexaSpeech("Não entendi. Pode reformular?", false, REPROMPT),
  );
}

function unauthorized(): Response {
  return Response.json(alexaSpeech(UNAUTHORIZED));
}

function badRequest(): Response {
  return new Response("invalid request", { status: 400 });
}

function unauthorizedRequest(): Response {
  return new Response("unauthorized", { status: 401 });
}

export default defineChannel({
  turnPolicy: "queue",
  audience: () => "private",
  routes: [
    POST("/alexa", async (request, { from }) => {
      const raw = await request.text();

      const verification = await verifyAlexaSignature(request, raw);
      if (!verification.ok) {
        console.warn(
          `[alexa] assinatura rejeitada: ${verification.reason ?? "motivo desconhecido"}`,
        );
        return unauthorizedRequest();
      }

      let envelope: AlexaEnvelope;
      try {
        envelope = JSON.parse(raw) as AlexaEnvelope;
      } catch {
        return badRequest();
      }

      if (!envelope?.request?.type || !envelope.request.timestamp) {
        return badRequest();
      }

      if (!isAlexaApplication(envelope)) {
        console.warn(
          "[alexa] applicationId inválido ou ALEXA_SKILL_ID não configurado",
        );
        return unauthorizedRequest();
      }

      if (!isFreshAlexaRequest(envelope)) {
        console.warn("[alexa] request antigo ou timestamp inválido");
        return unauthorizedRequest();
      }

      const userId = userIdOf(envelope);
      if (!userId || !isAllowedAlexaUser(userId)) {
        if (userId && !process.env.ALEXA_ALLOWED_USER_ID) {
          console.warn(
            `[alexa] allowlist vazia; configure ALEXA_ALLOWED_USER_ID com: ${userId}`,
          );
        } else {
          console.warn("[alexa] usuário fora da allowlist");
        }
        return unauthorized();
      }

      let tenantId: string;

      try {
        tenantId = getLegacyOwnerTenantId();
      } catch (error) {
        console.error(
          "[alexa] tenant do proprietário não configurado:",
          error instanceof Error ? error.message : error,
        );
        return Response.json(
          alexaSpeech(
            "A Alexa ainda não está vinculada a uma conta do Telegram configurada.",
          ),
        );
      }

      const alexaAuth = {
        attributes: { tenant_id: tenantId },
        authenticator: "alexa-skill",
        issuer: "alexa",
        principalId: userId,
        principalType: "user",
      };

      switch (envelope.request.type) {
        case "LaunchRequest":
          return launch();
        case "SessionEndedRequest":
          return stop();
        case "IntentRequest":
          break;
        default:
          return fallback();
      }

      const intent = envelope.request.intent?.name ?? "";

      if (intent === "AMAZON.HelpIntent") return help();
      if (
        intent === "AMAZON.StopIntent" ||
        intent === "AMAZON.CancelIntent" ||
        intent === "AMAZON.NavigateHomeIntent"
      ) {
        return stop();
      }
      if (intent === "AMAZON.FallbackIntent") return fallback();

      if (
        intent === "HojeIntent" ||
        intent === "AgendaHojeIntent" ||
        intent === "TarefasHojeIntent"
      ) {
        try {
          const voice = toVoiceText(
            await agendaDayVoice(tenantId, localDateKey(nowIso())),
            MAX_VOICE_CHARS,
          );
          return Response.json(alexaSpeech(voice));
        } catch (error) {
          console.error(
            "[alexa] falha ao consultar a agenda:",
            error instanceof Error ? error.message : error,
          );
          return Response.json(alexaSpeech(UNAVAILABLE));
        }
      }

      if (intent === "DiaIntent") {
        const dateKey = dateKeyFromSlot(
          envelope.request.intent?.slots?.date?.value,
        );

        if (!dateKey) {
          return Response.json(
            alexaSpeech(
              "Consigo consultar um dia específico. Repita, por exemplo: minha agenda para amanhã.",
            ),
          );
        }

        try {
          const voice = toVoiceText(
            await agendaDayVoice(tenantId, dateKey),
            MAX_VOICE_CHARS,
          );
          return Response.json(alexaSpeech(voice));
        } catch (error) {
          console.error(
            "[alexa] falha ao consultar o dia:",
            error instanceof Error ? error.message : error,
          );
          return Response.json(alexaSpeech(UNAVAILABLE));
        }
      }

      if (
        intent === "CriarTarefaIntent" ||
        intent === "CriarLembreteIntent"
      ) {
        const description =
          envelope.request.intent?.slots?.description?.value?.trim() ?? "";
        const example =
          intent === "CriarLembreteIntent"
            ? "me lembre de tomar remédio amanhã às 8 horas"
            : "crie uma tarefa reunião amanhã às 10 horas";

        if (!description) {
          return Response.json(
            alexaSpeech(
              `O que você quer agendar? Repita, por exemplo: ${example}.`,
            ),
          );
        }

        const schedule = parseVoiceSchedule(description);

        if (!schedule.title) {
          return Response.json(
            alexaSpeech(
              `O que eu devo ${intent === "CriarLembreteIntent" ? "lembrar" : "agendar"}? Repita incluindo o nome e o horário.`,
            ),
          );
        }

        if (!schedule.isoUtc) {
          return Response.json(
            alexaSpeech(
              `Preciso de uma data e horário. Repita a frase inteira, por exemplo: ${example}.`,
            ),
          );
        }

        if (schedule.ambiguousTime) {
          return Response.json(
            alexaSpeech(
              "Esse horário é da manhã ou da noite? Repita a frase incluindo 'da manhã' ou 'da noite'.",
              false,
              "Repita a frase completa.",
            ),
          );
        }

        if (new Date(schedule.isoUtc).getTime() <= Date.now()) {
          return Response.json(
            alexaSpeech(
              "Esse horário já passou. Repita com um horário futuro.",
            ),
          );
        }

        try {
          const profile = await getUserProfile(tenantId);

          if (!profile?.telegram_chat_id) {
            return Response.json(
              alexaSpeech(
                "Para receber o aviso no Telegram, abra o bot no Telegram e conclua o cadastro primeiro.",
                false,
                "Abra o bot no Telegram e tente de novo.",
              ),
            );
          }

          await createTask(tenantId, {
            title: schedule.title,
            due_at: schedule.isoUtc,
          });

          const when = localLabel(schedule.isoUtc);
          const message =
            intent === "CriarLembreteIntent"
              ? `Lembrete criado: ${schedule.title}, para ${when}. O aviso vai para o Telegram.`
              : `Tarefa criada: ${schedule.title}, para ${when}. O lembrete automático vai para o Telegram.`;

          return Response.json(
            alexaSpeech(
              toVoiceText(message, MAX_VOICE_CHARS),
              false,
              "Quer agendar outra coisa?",
            ),
          );
        } catch (error) {
          console.error(
            "[alexa] falha ao agendar:",
            error instanceof Error ? error.message : error,
          );
          return Response.json(alexaSpeech(UNAVAILABLE));
        }
      }

      const query = queryOf(envelope);
      if (!query) {
        return Response.json(
          alexaSpeech("Não entendi. Pode repetir?", false, REPROMPT),
        );
      }

      try {
        const delivery = await from(`alexa:${userId}`).send(query, {
          auth: alexaAuth,
        });
        const result = await delivery.result({
          signal: AbortSignal.timeout(REPLY_TIMEOUT_MS),
        });

        if (result.status === "failed") {
          console.error("[alexa] turno falhou");
          return Response.json(alexaSpeech(UNAVAILABLE));
        }

        const voice = toVoiceText(result.reply ?? "", MAX_VOICE_CHARS);
        if (!voice) {
          return Response.json(alexaSpeech(UNAVAILABLE));
        }

        return Response.json(alexaSpeech(voice));
      } catch (error) {
        console.error(
          "[alexa] falha ao responder:",
          error instanceof Error ? error.message : error,
        );
        return Response.json(alexaSpeech(SLOW));
      }
    }),
  ],
});
