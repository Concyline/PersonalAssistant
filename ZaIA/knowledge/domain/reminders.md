---
type: Domain Entity
title: Lembretes
description: Aviso programado para uma tarefa, com controle de envio e agenda.
resource: ../../lib/reminders.ts
tags: [dominio, lembretes, agenda, cron]
status: stable
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:03:48Z }
---

# Definição

Um lembrete guarda **quando avisar**. Ele pertence a uma tarefa; uma tarefa pode ter vários lembretes. O prazo da tarefa (`due_at`) agenda automaticamente um lembrete no mesmo horário; `set_reminder` serve para avisos extras em horários diferentes.

# Schema

Tabela `reminders`:

| Coluna | Tipo | Regra |
| --- | --- | --- |
| `id` | TEXT | UUID, chave primária. |
| `task_id` | TEXT | FK para `tasks`; `ON DELETE CASCADE`. |
| `remind_at` | TEXT | ISO 8601 UTC; precisa estar no futuro. |
| `sent_at` | TEXT | ISO UTC quando enviado; nulo = pendente. |
| `created_at` | TEXT | ISO UTC. |

O tenant vem da tarefa relacionada; listagem, criação e cancelamento verificam esse escopo.

# Invariantes

- `remind_at` precisa estar no futuro.
- Tarefa com `due_at` futuro ganha um lembrete automático; `set_reminder` no mesmo horário é idempotente e não duplica.
- Mudar o `due_at` remove o lembrete automático pendente no horário antigo e cria no novo.
- Só tarefa `open` aceita lembrete.
- Cancelar só funciona antes do envio (`sent_at IS NULL`).
- `list_reminders` mostra pendentes por padrão; pode filtrar por tarefa e intervalo.
- `sendDueReminders` pega no máximo 20 lembretes por execução; o claim aceita até 50.
- `markReminderSent` só atualiza se `sent_at IS NULL`; isso evita duplicidade.

# Envio

`agent/schedules/due-reminders.ts` roda `*/15 * * * *` e chama `sendDueReminders()`:

1. `claimDueReminders(now, 20)` busca lembretes vencidos de tarefas abertas com um destino privado registrado.
2. O destino vem de `user_profiles.telegram_chat_id` da mesma pessoa da tarefa.
3. Envia `⏰ Lembrete: <título>` com horário local.
4. Marca `sent_at`; falhas são logadas e contabilizadas.

# Tools

| Tool | Uso |
| --- | --- |
| `set_reminder` | Cria um aviso extra em horário diferente do prazo; no mesmo horário, retorna o automático. |
| `list_reminders` | Lista lembretes pendentes. |
| `cancel_reminder` | Remove um lembrete ainda não enviado. |
| `get_agenda` | Agrupa tarefas por dia local, com lembretes pendentes. |

# Limites

- Cron da Vercel Hobby pode atrasar até 15 minutos.
- Lembretes sem destino Telegram registrado não são enviados nem redirecionados a outra pessoa.
- Lembrete não é evento de calendário; não há integração externa.

# Relações

- [Tarefas](/domain/tasks.md)
- [Tempo](/domain/time.md)
- [Telegram](/integrations/telegram.md)
