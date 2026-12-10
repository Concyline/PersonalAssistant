---
type: Specification
title: Ferramentas do agente
description: Tools tipadas de domínio disponíveis ao agente e seus limites.
tags: [agente, ferramentas, tools]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Ferramentas do agente

O agente fala com o domínio apenas por tools tipadas (validadas com Zod), que chamam a camada `lib/` — nunca SQL direto:

| Área | Tools |
| --- | --- |
| Tempo | `get_current_datetime`, `local_datetime_to_utc` |
| Tarefas | `create_task`, `list_tasks`, `update_task`, `complete_task`, `delete_task` |
| Lembretes | `set_reminder`, `list_reminders`, `cancel_reminder`, `get_agenda` |
| Projetos | `create_project`, `list_projects`, `update_project` |
| Conhecimento | `create_entry`, `get_entry`, `update_entry`, `search_entries`, `link_entries`, `record_decision` |
| Identidade | `update_identity` |
| Delegação | `agent` |

## Limites

- Nenhuma tool aceita ID de tenant: o tenant vem do canal autenticado (ver [Usuários](../domain/users.md)).
- Ações destrutivas (excluir tarefa, cancelar lembrete) exigem confirmação antes da chamada.
- Tools padrão do runtime (shell, leitura/escrita de arquivos, web) permanecem desligadas; apenas a delegação `agent` é reativada explicitamente.
- Erros de validação voltam como erro tratável para o modelo corrigir a chamada, não como falha silenciosa.
