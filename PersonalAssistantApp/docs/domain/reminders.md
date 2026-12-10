---
type: Domain Concept
title: Lembretes
description: Quando avisar: agendamento, schedule, idempotência e agenda.
tags: [dominio, lembretes, agenda, schedule]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Lembretes

Um lembrete registra **quando avisar** sobre algo (uma tarefa ou um aviso avulso).

## Regras

- Criar, listar e cancelar lembretes; consultar a agenda do dia, da semana ou de um período.
- Um schedule consulta o banco periodicamente (no projeto de origem, a cada 15 minutos) e envia os lembretes vencidos — sem depender de conversa aberta.
- **Idempotência:** cada lembrete é enviado uma única vez; criar no mesmo horário para o mesmo item não duplica.
- Cancelar ou concluir a tarefa associada resolve os lembretes pendentes dela.
- Só conversas privadas; o aviso chega apenas ao tenant dono.

Relação com tarefas em [Tarefas](tasks.md); horários em [Tempo](time.md).
