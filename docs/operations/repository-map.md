---
type: Operations Guide
title: Mapa do repositório
description: Árvore do workspace sem artefatos gerados, onde rodar cada comando e o estado do git por subprojeto.
tags: [operacao, repositorio, workspace, git]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Mapa do repositório

```text
PersonalAssistant/                 workspace (NÃO é repositório git)
├── README.md                      roteador para pessoas
├── AGENTS.md                      roteador para agentes
├── docs/                          bundle OKF v0.3 da raiz (este)
│   ├── AGENTS.md                  índice do bundle
│   ├── log.md                     histórico do bundle
│   ├── product/ architecture/ operations/ reference/
├── ZaIA/                          agente eve (git próprio)
│   ├── agent/                     agent.ts, instructions.md, channels/, tools/, schedules/
│   ├── lib/                       domínio (tarefas, lembretes, tempo, ...)
│   ├── db/migrations/             schema versionado do Turso
│   ├── knowledge/                 bundle OKF v0.2 da ZaIA (index.md, log.md)
│   ├── docs/                      artefatos (harness, modelo Alexa) — não é bundle
│   ├── scripts/migrate.ts  tests/multi-tenant.test.ts
│   └── package.json               scripts: dev, db:migrate, test, typecheck
└── PersonalAssistantApp/          app Android (sem git próprio em 2026-12-10)
    ├── app/src/main/java/com/personalassistant/app/
    │   ├── ui/ viewmodel/ data/ emotion/ model/
    ├── docs/                      bundle OKF v0.3 do app (AGENTS.md por diretório)
    ├── build.gradle.kts  settings.gradle.kts  gradlew.bat
    └── README.md
```

## Onde rodar o quê

| Tarefa | Diretório | Comando |
| --- | --- | --- |
| Agente local | `ZaIA/` | `npm run dev` |
| Migrações do Turso | `ZaIA/` | `npm run db:migrate` |
| Testes/typecheck da ZaIA | `ZaIA/` | `npm test` · `npm run typecheck` |
| Build/APK do app | `PersonalAssistantApp/` | `.\gradlew.bat assembleDebug` |
| Testes do app | `PersonalAssistantApp/` | `.\gradlew.bat testDebugUnitTest` |

## Estado do git (conferido em 2026-12-10)

- A **raiz não é repositório git** e `PersonalAssistantApp/` também não
  tinha `.git`. Só `ZaIA/` é versionada. Antes de commitar, confirme o
  diretório e rode `git status` dentro de `ZaIA/`.
- Em 2026-12-10 havia alteração não commitada em
  `ZaIA/agent/channels/android.ts` — preservar até o Áureo mandar
  commitar. Não assuma que `docs/` da raiz está versionado.
- Artefatos gerados e fora do mapa: `.gradle/`, `build/` (Android),
  `node_modules/`, `.output/`, `.eve/.workflow-data/` (ZaIA). Eles não
  se documentam nem se versionam; segredos ficam fora via `.env.local`
  e env vars da Vercel.
