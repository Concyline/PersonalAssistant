---
type: Decision
title: "Canal: Telegram"
description: Usar Telegram como interface principal do v1, com skill Alexa opcional e sem frontend próprio.
tags: [decisao, canal, telegram]
status: stable
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:43:09Z }
sources:
  - id: plan
    resource: ../references/plan.md
    title: Plano de Projeto — Assistente Pessoal
---

# Contexto

O assistente precisa estar disponível no celular, com captura rápida e notificações proativas. Construir um frontend próprio atrasaria o v1 e adicionaria autenticação, deploy e manutenção. A skill Alexa é uma extensão de voz opcional; o Telegram continua sendo o canal principal.

# Decisão

Usar o Telegram como interface principal, com:

- Bot criado no BotFather.
- Canal nativo do eve em `agent/channels/telegram.ts`.
- Apenas conversas privadas.
- Cadastro automático por `message.from.id`, com dados isolados por tenant.
- Sem allowlist para iniciar o cadastro; grupos continuam ignorados.
- Webhook apontando para `/telegram/inbound`, que também trata áudio.
- Skill Alexa opcional, protegida por assinatura e allowlist, para consultas e agendamento por voz.

# Alternativas

| Alternativa | Por que não |
| --- | --- |
| WhatsApp | API mais burocrática; exigiria Kapso ou outro provedor. |
| Frontend web | Mais tempo; não resolve mobilidade nem notificações. |
| CLI/TUI | Ótimo para desenvolvimento, ruim para uso diário no celular. |

# Consequências

- O BotFather é parte do setup.
- O webhook precisa ser regravado se o token ou o domínio mudarem.
- O canal nativo não entende voz; a rota de áudio com Groq é obrigatória.
- Uma conta nova recebe uma pergunta sobre como prefere ser chamada.
- O nome preferido pode ser alterado com `/identidade` ou por pedido em linguagem natural.
- Registros anteriores permanecem associados à conta proprietária padrão durante a migração.

# Relações

- [Telegram](/integrations/telegram.md)
- [Sem frontend](/decisions/0004-sem-frontend.md)
- [Deploy](/operations/deploy.md)
