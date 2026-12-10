---
type: Domain Concept
title: Tarefas
description: O quê e quando: status, prioridade, prazo e ciclo de vida de uma tarefa.
tags: [dominio, tarefas]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Tarefas

Uma tarefa registra **o quê** fazer e, quando houver, **quando** (`due_at`), com prioridade e status.

## Ciclo de vida

1. **Criar** — com título e, opcionalmente, prazo, prioridade e projeto.
2. **Atualizar** — título, prazo, prioridade, status ou projeto.
3. **Concluir** — marcar como feita, sem apagar o histórico.
4. **Excluir** — somente com confirmação explícita da pessoa.

## Regras

- Só existem dentro do tenant autenticado (ver [Usuários](users.md)).
- Um prazo futuro pode gerar um lembrete associado (ver [Lembretes](reminders.md)); atualizar o prazo move esse lembrete.
- Ações destrutivas pedem confirmação antes de executar.
- Tempos são interpretados no fuso da conversa e gravados em UTC (ver [Tempo](time.md)).
