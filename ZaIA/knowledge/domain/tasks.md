---
type: Domain Entity
title: Tarefas
description: Unidade de trabalho com prazo, prioridade e status, persistida no Turso.
resource: ../../lib/tasks.ts
tags: [dominio, tarefas, turso]
status: stable
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:03:48Z }
---

# Definição

Uma tarefa guarda **o quê** precisa ser feito e **quando**. Toda tarefa criada com `due_at` futuro ganha um lembrete automático no mesmo horário; lembretes extras continuam separados. Veja [lembretes](/domain/reminders.md).

# Schema

Tabela `tasks` (migrações `0001_init.sql`, `0002_knowledge.sql` e `0004_multi_tenant.sql`):

| Coluna | Tipo | Regra |
| --- | --- | --- |
| `id` | TEXT | UUID, chave primária. |
| `tenant_id` | TEXT | Dono dos dados; consultas sempre filtram pelo tenant autenticado. |
| `title` | TEXT | Obrigatório, não vazio. |
| `notes` | TEXT | Contexto livre. |
| `status` | TEXT | `open`, `done` ou `cancelled`. |
| `priority` | TEXT | `low`, `normal` ou `high`; padrão `normal`. |
| `due_at` | TEXT | Prazo em ISO 8601 UTC; pode ser nulo. |
| `project_id` | TEXT | FK para `projects`; `ON DELETE SET NULL`. |
| `entry_id` | TEXT | FK para `entries`; `ON DELETE SET NULL`. |
| `created_at` | TEXT | ISO UTC. |
| `updated_at` | TEXT | ISO UTC. |
| `completed_at` | TEXT | ISO UTC quando concluída. |

# Invariantes

- Título vazio é rejeitado.
- `due_at`, quando informado, é normalizado para ISO UTC.
- `due_at` futuro cria um lembrete automático no mesmo horário; mudar o prazo move o lembrete pendente.
- Tarefa sem `due_at` não tem lembrete automático, porque não há horário para avisar.
- Concluir é idempotente: tarefa já `done` retorna como está.
- Tarefa `cancelled` não pode ser concluída.
- Excluir usa `cancel` por padrão; `delete` remove a tarefa e seus lembretes.
- Projeto informado precisa existir.
- Cada tarefa pertence ao tenant autenticado; IDs de outras pessoas não permitem leitura nem alteração.
- `entry_id` existe no schema, mas nenhuma tool o preenche hoje.

# Consultas

- `list_tasks` lista por padrão apenas `open`.
- Ordem: prazo mais próximo primeiro; sem prazo por último; depois criação mais recente.
- Limite padrão 20; máximo 50.
- `overdue_only` considera apenas tarefas abertas com `due_at` no passado.

# Tools

| Tool | Uso |
| --- | --- |
| `create_task` | Cria a tarefa; `due_at` futuro gera lembrete automático no mesmo horário. |
| `list_tasks` | Lista pendentes, atrasadas, concluídas ou todas. |
| `update_task` | Altera título, notas, prioridade, prazo ou projeto. |
| `complete_task` | Marca como concluída. |
| `delete_task` | Cancela ou apaga; sempre pede aprovação. |

# Relações

- [Lembretes](/domain/reminders.md)
- [Projetos](/domain/projects.md)
- [Entradas](/domain/entries.md)
- [Tempo](/domain/time.md)
