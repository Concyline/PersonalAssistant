---
type: Decision
title: "Memória: preferências duráveis"
description: Memória geral via fileMemory + Vercel Blob ainda não implementada; nome preferido e modo de resposta são configurações operacionais por tenant.
tags: [decisao, memoria, preferencias, pendente]
status: draft
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:03:48Z }
sources:
  - id: plan
    resource: ../references/plan.md
    title: Plano de Projeto — Assistente Pessoal
---

# Contexto

Preferências como "prefiro reuniões de manhã" deveriam sobreviver a novas sessões e redeploys. O [Plano de Projeto](/references/plan.md) decidiu usar `fileMemory()` + Vercel Blob para não construir um provider próprio.

# Estado atual

**Parcial.** A memória geral ainda não está implementada e não existe `agent/memory/`. O nome preferido fica em `user_profiles` e o modo de resposta texto/voz do Telegram em `telegram_preferences`, ambos por tenant; isso não substitui a decisão de memória geral.

# Decisão registrada

Quando for implementado:

- Usar `fileMemory()` com Vercel Blob.
- Guardar apenas preferências e fatos duráveis, nunca segredos.
- Escopo por principal.
- Evitar duplicatas a cada conversa.

# Alternativas

| Alternativa | Por que não agora |
| --- | --- |
| Provider próprio | Complexidade além da necessidade atual. |
| Tabela `entries` como memória | Mistura conhecimento curado com preferências operacionais. |
| Não ter memória | Limita a experiência, mas é o estado atual. |

# Consequências

- Preferências gerais ainda não são lembradas entre conversas; o modo de resposta Telegram é a exceção operacional documentada em [Telegram](/integrations/telegram.md).
- A decisão precisa ser implementada ou revista; enquanto isso, `status: draft`.
- Ao implementar, atualizar este conceito, as instructions e o `log.md`.

# Relações

- [Visão](/product/vision.md)
- [Arquitetura](/architecture/overview.md)
