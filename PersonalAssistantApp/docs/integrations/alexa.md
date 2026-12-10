---
type: Integration
title: Alexa
description: Skill de voz opcional, restrita à conta proprietária autorizada.
tags: [integracoes, alexa, voz]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Alexa

Integração opcional de voz, fora do fluxo principal do Telegram.

## Comportamento

- Consulta agenda e cria tarefas/lembretes por voz, **somente** para a conta proprietária autorizada.
- Valida assinatura da requisição, `applicationId` da skill, timestamp e allowlist de usuário (`userId`).
- A conta autorizada opera sobre o tenant proprietário: isso é configuração operacional, não um recurso compartilhado entre contas.
- Sem a conta proprietária vinculada, a skill responde que não está vinculada, em vez de gravar em tenant errado.

## Variáveis de ambiente (apenas nomes)

`ALEXA_SKILL_ID`, `ALEXA_ALLOWED_USER_ID`, `TELEGRAM_LEGACY_OWNER_ID` (tenant proprietário) e `ALEXA_SKIP_SIGNATURE` (apenas desenvolvimento local; ignorado em produção).

## Limites

- Uma única conta autorizada enquanto houver compartilhamento do tenant proprietário.
- A skill não expõe tarefas/lembretes de outras contas.
