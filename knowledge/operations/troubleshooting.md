---
type: Runbook
title: Troubleshooting
description: Sintomas comuns, causas prováveis e correções.
tags: [operacao, troubleshooting, telegram, audio, tempo]
status: stable
stale_after: 2027-05-19T00:00:00Z
generated: { by: opencode/iceman-contributor-free, at: 2026-12-07T19:00:00Z }
---

# Telegram e webhook

| Sintoma | Causa provável | Correção |
| --- | --- | --- |
| Bot não responde | Webhook em URL errada | Revisar `getWebhookInfo.url`; apontar para `/telegram/inbound`. |
| Bot não responde e log mostra `no such table: telegram_rate_limits` | Migrações pendentes no Turso | `npm run db:migrate` (aplicar `0005_telegram_rate_limit.sql` e demais). |
| `401` no webhook | Secret diferente entre Telegram e deploy | Regravar o webhook com o secret do deploy. |
| `401`/`403` em qualquer rota pública | Deployment Protection (SSO) ativa na Vercel | `vercel project protection disable <projeto> --sso`. |
| `404` em `/telegram/inbound` | Deploy antigo ou rota não compilada | Conferir manifest e refazer deploy. |
| Bot para após renomear projeto | Domínio `*.vercel.app` mudou | Regravar webhook; evitar renomear. |
| `MODEL_CALL_FAILED ... not supported for vision` | Foto/documento no histórico e modelo sem visão | `uploadPolicy: "disabled"` no canal ou usar modelo com visão; iniciar conversa nova. |
| `MODEL_CALL_FAILED ... usage limit reached` | Cota mensal do OpenCode Go esgotada | Trocar de modelo, ativar Extra Usage ou aguardar o reset. |

# Áudio

| Sintoma | Causa provável | Correção |
| --- | --- | --- |
| Bot responde "🎤 Tive um problema…" | Falha no Groq ou download | `npx vercel logs --since 30m`; filtrar `[telegram-audio]`. |
| `Groq HTTP 400: file must be one of…` | Arquivo enviado como `.oga` | Normalizar para `audio.ogg` (já implementado). |
| `404` em `/audio/transcriptions` no opencode-go | Provider não tem STT | Usar Groq. |
| Áudio chega vazio no modelo | Webhook ainda em `/eve/v1/telegram` | Apontar para `/telegram/inbound`. |

# Tempo e lembretes

| Sintoma | Causa provável | Correção |
| --- | --- | --- |
| Lembrete com hora errada | Data local gravada como UTC | Usar `local_datetime_to_utc` antes de gravar. |
| Lembrete duplicado | `sent_at` não gravado | Conferir `claimDueReminders` + `markReminderSent`. |
| Agenda mostra dia errado | Intervalo local mal calculado | Usar `localDayRangeUtc`/`localDayLabel`. |

# Ambiente e build

| Sintoma | Causa provável | Correção |
| --- | --- | --- |
| Env var nova não vale | Deploy antigo | `vercel env` + `eve deploy`. |
| Env var existe no `.env.local` mas não na Vercel | `eve deploy` só puxa; não envia segredos | `vercel env add <NOME> --environment production --value "<valor>" --project <projeto> --scope <time> --yes` e refazer deploy. |
| `Cannot find module 'eve/...'` | Dependências desatualizadas | `npm install`. |
| Typecheck quebra em Zod | Versões incompatíveis | Manter `zod@4.6.7` e `ai@7`. |

# Logs

```sh
npx vercel logs --since 30m --non-interactive
```

# Relações

- [Telegram](/integrations/telegram.md)
- [Deploy](/operations/deploy.md)
- [Migrações](/operations/migrations.md)
