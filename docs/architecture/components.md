---
type: Architecture
title: Componentes do workspace
description: ZaIA, PersonalAssistantApp e serviços externos — stack, ponto de entrada e comando de cada um.
tags: [arquitetura, componentes, workspace, zaia, android]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: zaia-package
    resource: ../../ZaIA/package.json
    title: ZaIA — package.json
  - id: android-readme
    resource: ../../PersonalAssistantApp/README.md
    title: PersonalAssistantApp — README
---

# Componentes do workspace

| Componente | Onde | Stack | Papel | Documentação dona |
| --- | --- | --- | --- | --- |
| **ZaIA** | `ZaIA/` | eve 1.x, TypeScript 7 + Zod, Node 26; modelo `deepseek-v4.1-flash` via opencode-go | Agente em produção: canais Telegram/Alexa/Android, 23 tools tipadas, domínio em `lib/`, schedule de lembretes | [`ZaIA/knowledge/`](../../ZaIA/knowledge/index.md) (v0.2) |
| **PersonalAssistantApp** | `PersonalAssistantApp/` | Java + MVVM, AndroidX pinado, `minSdk 22` (Android 5.1.1), `HttpURLConnection` | Único rosto do assistente no tablet: gestos, voz pt-BR, expressões; cliente HTTP do canal Android | [`PersonalAssistantApp/docs/`](../../PersonalAssistantApp/docs/AGENTS.md) (v0.3) |
| **Turso** (externo) | — | libSQL gerenciado | Persistência multi-tenant; mesmo banco em local, preview e produção | Conceito `operations/migrations` da ZaIA |
| **Vercel** (externo) | — | deploy via eve | Hospeda a ZaIA (`lumia-assistant.vercel.app`) | Conceito `operations/deploy` da ZaIA |

## Pontos de entrada no código

- ZaIA: `ZaIA/agent/agent.ts` (modelo/runtime), `ZaIA/agent/instructions.md`
  (persona), `ZaIA/agent/channels/` (eve, Telegram, Alexa, Android),
  `ZaIA/agent/tools/` (23 tools + delegação), `ZaIA/lib/` (domínio),
  `ZaIA/db/migrations/` (schema versionado), `ZaIA/scripts/migrate.ts`.[^zaia-package]
- PersonalAssistantApp: `app/src/main/java/com/personalassistant/app/`
  — `ui/AvatarActivity` (única tela), `ui/AvatarView` (rosto em Canvas),
  `viewmodel/AssistantViewModel`, `data/AndroidChannelRepository`
  (HTTP síncrono), `emotion/EmotionDetector`.[^android-readme]

## Comandos (resumo; a fonte são os READMEs de cada um)

```powershell
# ZaIA — a partir de ZaIA\
npm run db:migrate   # aplica migrações do Turso (lê .env.local)
npm run dev          # TUI do eve
npm run typecheck
npm test             # tests/multi-tenant.test.ts

# PersonalAssistantApp — a partir de PersonalAssistantApp\
.\gradlew.bat assembleDebug -PandroidApiKey=<valor de ANDROID_API_KEY do servidor>
.\gradlew.bat testDebugUnitTest
```

Segredos: somente nomes de variáveis de ambiente nesta documentação
(ex.: `OPENCODE_GO_API_KEY`, `TURSO_DATABASE_URL`, `ANDROID_API_KEY`);
valores ficam no `.env.local` da ZaIA e nas env vars da Vercel.

[^zaia-package]: Scripts e dependências declarados no `package.json` da ZaIA.
[^android-readme]: Estrutura MVVM e build descritos no README do app.
