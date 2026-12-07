---
type: Runbook
title: Deploy na Vercel
description: Vincular, publicar e verificar o agente na Vercel.
tags: [operacao, deploy, vercel, env]
status: stable
stale_after: 2027-05-19T00:00:00Z
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:43:09Z }
---

# Pré-requisitos

- Projeto na Vercel.
- Variáveis de ambiente configuradas em Production e Preview.
- Banco Turso migrado.
- Migration `0004_multi_tenant.sql` aplicada antes de publicar o canal multiusuário.

# Variáveis

| Variável | Obrigatória | Usada por |
| --- | --- | --- |
| `OPENCODE_GO_API_KEY` | Sim | `agent/agent.ts` |
| `TURSO_DATABASE_URL` | Sim | `lib/db.ts`, `scripts/migrate.ts` |
| `TURSO_AUTH_TOKEN` | Sim | `lib/db.ts`, `scripts/migrate.ts` |
| `TELEGRAM_BOT_TOKEN` | Sim | Canal, lembretes e áudio. |
| `TELEGRAM_BOT_USERNAME` | Sim | Canal nativo. |
| `TELEGRAM_WEBHOOK_SECRET_TOKEN` | Sim | Webhook. |
| `TELEGRAM_LEGACY_OWNER_ID` | Sim, com dados legados ou Alexa | ID do tenant proprietário, usado no backfill e pela conta Alexa atual. |
| `GROQ_API_KEY` | Só para áudio | Transcrição. |
| `GEMINI_API_KEY` | Só para resposta falada | Gemini TTS gratuito; usado enquanto o modo de voz estiver ativo. |
| `ALEXA_SKILL_ID` | Só para Alexa | Validação do `applicationId`. |
| `ALEXA_ALLOWED_USER_ID` | Só para Alexa | Allowlist dos `userId` da Alexa. |
| `ALEXA_SKIP_SIGNATURE` | Não em produção | Bypass local da assinatura. |

# Comandos

```sh
npx eve link --non-interactive --project <name-or-id> [--team <team-id-or-slug>]
npx eve deploy --non-interactive --yes [--project <name-or-id>]
```

Verificação:

```sh
npx vercel ls
npx vercel inspect <dominio-de-producao>
```

# Publicação atual

- Em 2026-11-24, o deploy de produção ficou `Ready` em `https://lumia-assistant.vercel.app`.
- A migração `0004_multi_tenant.sql` foi aplicada ao banco configurado por `TURSO_DATABASE_URL`.
- `getWebhookInfo` confirmou `https://lumia-assistant.vercel.app/telegram/inbound`, sem erro registrado.

# Critérios de aceite

- Deploy mais novo `● Ready` em Production.
- Domínio de produção aponta para esse deploy.
- `POST /telegram/inbound` sem secret retorna `401`.
- `POST /alexa` sem assinatura retorna `401`.
- `404` significa que a rota não subiu.
- `getWebhookInfo` sem erro.

# Armadilhas

- `eve deploy` puxa variáveis para `.env.local`; ele **não** envia segredos locais para a Vercel. Use `vercel env`.
- Variável nova ou alterada só vale em deploy novo.
- Não renomeie o projeto na Vercel depois do webhook.
- Deployment Protection da Vercel bloqueia o ASK; a rota `/alexa` precisa ser pública.
- Não commite `.env.local`.

# Relações

- [Telegram](/integrations/telegram.md)
- [Alexa](/integrations/alexa.md)
- [Migrações](/operations/migrations.md)
- [Troubleshooting](/operations/troubleshooting.md)
