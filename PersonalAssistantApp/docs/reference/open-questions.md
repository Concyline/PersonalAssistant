---
type: Open Questions
title: Questões abertas
description: Decisões pendentes antes de implementar o PersonalAssistantApp neste diretório.
tags: [referencia, questoes-abertas]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Questões abertas

## Q1 — O que é o PersonalAssistantApp em relação à ZaIA? (decidido em 2026-12-10)

É a **tela Android** da ZaIA: um app de rosto (estilo Pet Face) num tablet com
Android 5.1.1, que conversa via HTTP com o agente em produção. Não é reescrita
do agente nem frontend de dados: o cérebro continua no eve/Vercel. Ver
[App Android](../architecture/android-app.md).

## Q2 — Quais integrações entram na primeira entrega? (parcial)

O canal Android da ZaIA já existe (`POST /android/messages`, bearer
`ANDROID_API_KEY`, tenant do proprietário resolvido no servidor) e o app está
conectado a ele; o contrato foi verificado contra produção em 2026-12-10.
Falta testar voz de verdade: no emulador API 22 o reconhecimento retorna vazio
e o rosto cai no estado triste, como previsto. Áudio/TTS do lado do Telegram
e Alexa continuam como estão no projeto do agente.

## Q3 — Modelo e provider

Confirmar modelo, provider (endpoint compatível com OpenAI), reasoning e limites (visão sim/não) antes de gerar o código — a ausência de visão já quebrou sessões no projeto de origem ao aceitar uploads.

## Q4 — Reaproveitar ou recriar domínio e banco?

Decidir se `lib/` e as migrações são portados de `C:\ia\PersonalAssistant` ou recriados aqui do zero. Portar exige aplicar a migração multi-tenant preservando o tenant proprietário (ver [Migrações](../operations/migrations.md)).

## Q5 — Revisão humana do bundle

Todo este bundle está `draft` e sem `verified`. A revisão de Áureo é o portão para marcar conceitos `stable`; até lá, trate o conteúdo como definição-alvo, não como fato implementado.
