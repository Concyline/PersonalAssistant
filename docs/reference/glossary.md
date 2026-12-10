---
type: Glossary
title: Glossário do workspace
description: Termos usados nos três bundles do workspace PersonalAssistant.
tags: [referencia, glossario, okf, workspace]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Glossário do workspace

| Termo | Significado |
| --- | --- |
| **Workspace** | A pasta `PersonalAssistant/` que reúne ZaIA + PersonalAssistantApp. Não é repositório git. |
| **Bundle OKF** | Pasta de Markdown com frontmatter YAML no Open Knowledge Format; um por escopo (raiz, ZaIA, app). |
| **Conceito** | Um arquivo `.md` do bundle; o caminho é a identidade. Todo conceito tem `type` no frontmatter. |
| **ZaIA** | O agente/servidor (eve + TypeScript): cérebro único dos dados. |
| **PersonalAssistantApp** | O app Android (Java/MVVM) do tablet: só a face do assistente. |
| **eve** | Framework que compila o diretório `ZaIA/agent/` num agente executável (canais, tools, schedules). |
| **Canal** | Porta de entrada do agente: Telegram, Alexa ou Android (HTTP). Todos usam as mesmas tools e o mesmo banco. |
| **Tenant** | Espaço de dados isolado por conta. Telegram: `message.from.id`; Android/Alexa: conta proprietária resolvida no servidor. |
| **Tool** | Função tipada (Zod) do agente que chama `ZaIA/lib/`; nunca fala SQL nem aceita ID de tenant como argumento. |
| **Turso / libSQL** | Banco gerenciado onde vivem usuários, tarefas, lembretes, projetos e entradas. |
| **Divulgação progressiva** | Ler índice → conceito necessário, sem carregar o bundle inteiro. |
