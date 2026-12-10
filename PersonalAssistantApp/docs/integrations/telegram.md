---
type: Integration
title: Telegram
description: Canal principal do v1: conversa privada multiusuário, transcrição de áudio e modo de resposta texto/voz.
tags: [integracoes, telegram, canal]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Telegram

Canal principal do v1 (ver [decisões](../reference/decisions.md)).

## Comportamento

- Só conversas **privadas**; mensagens de grupos são ignoradas.
- O ID autenticado de quem envia (`message.from.id`) é o tenant; a primeira conversa cria o cadastro e pede o nome preferido.
- Webhook validado por `secret_token`, com comparação em tempo constante.
- Mensagens de voz/áudio são baixadas e transcritas (Whisper) antes de entrar no agente; o áudio **não** é persistido.
- Resposta padrão em texto. Um pedido explícito de voz ativa o modo voz (síntese em português) até a pessoa pedir texto novamente; o modo é persistido por usuário no banco.
- Transcrição e síntese são serviços de terceiros: o conteúdo de voz das contas autorizadas trafega para esses provedores. Sem essas chaves, o canal de texto continua funcionando.

## Variáveis de ambiente (apenas nomes)

`TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME`, `TELEGRAM_WEBHOOK_SECRET_TOKEN`, `GROQ_API_KEY` (só áudio), `GEMINI_API_KEY` (só resposta falada) e `TELEGRAM_LEGACY_OWNER_ID` (conta proprietária, quando houver dados legados/Alexa).

## Limites

- Sem grupos, sem compartilhamento entre contas no v1 (ver [escopo](../product/scope.md)).
- Uploads de foto/documento dependem do modelo aceitar visão; se o modelo não aceitar, o canal deve recusar o upload em vez de quebrar a sessão.
