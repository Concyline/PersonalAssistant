---
type: Runbook
title: Deploy na Vercel
description: Vincular, publicar e verificar o agente na Vercel.
tags: [operacao, deploy, vercel, env]
status: stable
stale_after: 2027-05-19T00:00:00Z
generated: { by: opencode/iceman-contributor-free, at: 2026-12-07T19:00:00Z }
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
| `TELEGRAM_LEGACY_OWNER_ID` | Sim, com dados legados, Alexa ou Android | ID do tenant proprietário, usado no backfill e pelas contas Alexa/Android atuais. |
| `ANDROID_API_KEY` | Só para Android | Bearer pessoal exigido nas rotas `/android/*`; sem ela o canal responde `503`. |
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

- Em 2026-12-10, o deploy de produção `lumia-assistant-higfi4479-aureo-joses-projects.vercel.app` ficou `Ready` em `https://lumia-assistant.vercel.app` com o canal Android (`agent/channels/android.ts`), sem tocar nos canais Telegram/Alexa.
- `ANDROID_API_KEY` (valor gerado localmente, não exibido nem commitado) foi gravada em Production e Preview via `vercel env add`.
- Verificação pós-deploy: `POST /android/messages` sem token retorna `401` e com token e corpo vazio retorna `400`; `POST /telegram/inbound` sem secret retorna `401`; `POST /alexa` sem assinatura retorna `401`.

# Publicação de 2026-12-09

- O deploy de produção `dpl_3J6LEC181EdH35UfvKhz9bSaPCn1` (commit `fd8d422`) ficou `Ready` em `https://lumia-assistant.vercel.app` com `deepseek-v4.1-flash` (`reasoning: "high"`).
- `OPENCODE_GO_API_KEY` foi sobrescrita em Production na Vercel a partir do `.env.local` local via `vercel env add --force`; o valor não foi exibido nem commitado.
- Verificação pós-deploy: o domínio aponta para o deploy novo; `POST /telegram/inbound` sem secret retorna `401`; `POST /alexa` sem assinatura retorna `401`; `getWebhookInfo` confirma `https://lumia-assistant.vercel.app/telegram/inbound` com `allowed_updates: [message, callback_query]`, `pending_update_count=0` e sem erro registrado.

# Publicação de 2026-12-07

- Em 2026-12-07, o deploy de produção ficou `Ready` em `https://lumia-assistant.vercel.app` com o modelo de emergência `iceman-contributor-free` (`reasoning: "xhigh"`).
- As variáveis de Telegram, Turso, Groq, Gemini, Alexa e `OPENCODE_GO_API_KEY` foram gravadas em Production na Vercel via `vercel env add`.
- O SSO/Deployment Protection do projeto foi desativado (`vercel project protection disable lumia-assistant --sso`); sem isso o webhook do Telegram recebe 401.
- As migrações `0005_telegram_rate_limit.sql` e `0007_reminder_claims.sql` foram aplicadas ao Turso.
- `getWebhookInfo` confirmou `https://lumia-assistant.vercel.app/telegram/inbound`, com `allowed_updates: [message, callback_query]` e sem erro registrado.

# Publicação de 2026-11-24

- Deploy de produção `Ready` em `https://lumia-assistant.vercel.app`.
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
- Deployment Protection da Vercel bloqueia o webhook do Telegram e o ASK da Alexa; desative o SSO ou configure bypass para as rotas públicas.
- Migração pendente no Turso derruba o canal Telegram mesmo com o deploy saudável; rode `npm run db:migrate` antes de testar.
- Modelo sem suporte a visão quebra a sessão ao receber foto/documento; limite `uploadPolicy` no canal.
- Não commite `.env.local`.

# Relações

- [Telegram](/integrations/telegram.md)
- [Alexa](/integrations/alexa.md)
- [Android](/integrations/android.md)
- [Migrações](/operations/migrations.md)
- [Troubleshooting](/operations/troubleshooting.md)
