---
type: Domain Concept
title: Tempo
description: UTC no banco, America/Sao_Paulo na borda; interpretação de datas relativas.
tags: [dominio, tempo, fuso-horario]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Tempo

- **No banco:** tudo em UTC (`due_at`, horários de lembrete, `created_at`, `sent_at`).
- **Na borda:** a conversa acontece em `America/Sao_Paulo`. Expressões como “amanhã às 9h” são convertidas para UTC antes de gravar, e horários são exibidos convertidos de volta.
- Nunca grave hora local como se fosse UTC.
- Datas relativas (“hoje”, “semana que vem”) são resolvidas a partir do instante atual da conversa, não da data do deploy.
- A agenda do dia/semana usa o dia local da pessoa, não o dia UTC.
