---
type: Scope
title: Escopo do workspace
description: Limites do v1 do workspace PersonalAssistant e o que cada componente é dono.
tags: [produto, escopo, v1, workspace]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: zaia-vision
    resource: ../../ZaIA/knowledge/product/vision.md
    title: Visão e escopo da ZaIA
  - id: android-scope
    resource: ../../PersonalAssistantApp/docs/product/scope.md
    title: Escopo do v1 (PersonalAssistantApp)
---

# Escopo do workspace

## Dentro do v1 (por componente)

| Componente | Dono de | Fora do seu escopo |
| --- | --- | --- |
| **ZaIA** | Agente, tools, domínio (`lib/`), banco/migrações, canais Telegram/Alexa/Android, deploy na Vercel | Frontend web (decisão 0004); a tela do tablet |
| **PersonalAssistantApp** | Tela do rosto, gestos/voz no aparelho, cliente HTTP do canal Android, build/APK | Qualquer regra de domínio ou persistência própria; aprovar interações pela tela (futuro) |
| **Raiz (`docs/`)** | Só conhecimento do workspace: visão integrada, arquitetura integrada, mapa do repositório, convenções entre bundles | Conceitos de domínio/integração/operação dos subprojetos (são dos bundles deles) |

## Critérios de aceite do workspace

- Uma pessoa nova é cadastrada no Telegram, diz como quer ser chamada e
  cria/lista/conclui a primeira tarefa em minutos.[^zaia-vision]
- O mesmo dado criado pelo app Android aparece no Telegram, e vice-versa
  (mesmo tenant, mesmo Turso) — coberto pelos testes da ZaIA.
- Lembretes vencidos chegam uma única vez pelo schedule, inclusive sem
  conversa aberta.
- A resposta do canal Android chega síncrona ao app (texto e, com
  `voice: true`, MP3); falha de voz degrada para texto, nunca para erro
  mudo.

## Fora do v1

Grupos compartilhados, frontend web, WhatsApp, Google Calendar/Gmail e
finanças; memória geral de preferências entre conversas, resumo matinal
e revisão noturna (planejados, ainda não implementados); push proativo
para o app Android (FCM).[^zaia-vision] O escopo mais fino de cada lado
está nos bundles donos.[^android-scope]

[^zaia-vision]: Bundle da ZaIA, conceito `product/vision.md`.
[^android-scope]: Bundle do PersonalAssistantApp, conceito `product/scope.md`.
