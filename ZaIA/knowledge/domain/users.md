---
type: Domain Entity
title: Usuários e tenants
description: Cadastro individual, nome preferido e isolamento dos dados de cada conta.
resource: ../../lib/user-profiles.ts
tags: [dominio, usuarios, tenants, identidade]
status: stable
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:43:09Z }
---

# Definição

Cada conversa privada do Telegram pertence a um tenant. O tenant ID é o `message.from.id` convertido para texto; ele identifica a conta, não o aparelho. Tarefas, lembretes, projetos e entradas são consultados e alterados somente dentro desse tenant.

## Cadastro e identidade

- O primeiro contato privado cria uma linha em `user_profiles` e inicia o cadastro.
- A ZaIA pergunta como a pessoa quer ser chamada; não usa automaticamente o nome do perfil do Telegram.
- `preferred_name` fica salvo para as próximas conversas.
- As tools que leem ou alteram dados ficam bloqueadas até o nome preferido ser salvo; `update_identity` é a exceção necessária para concluir o cadastro.
- A pessoa pode pedir uma alteração a qualquer momento ou usar `/identidade`; `update_identity` salva o novo nome.
- `telegram_chat_id` guarda o destino privado usado para lembretes.

## Dados legados

A migração `0004_multi_tenant.sql` marca os registros anteriores com um tenant temporário sem apagar conteúdo. `TELEGRAM_LEGACY_OWNER_ID` define o tenant proprietário; no primeiro contato dessa conta, o app atribui a ela as tarefas, projetos e entradas existentes. Os lembretes continuam ligados às tarefas e as preferências de voz continuam ligadas ao ID numérico original.

# Schema

Tabela `user_profiles`:

| Coluna | Regra |
| --- | --- |
| `tenant_id` | ID da conta do Telegram; chave primária. |
| `preferred_name` | Nome escolhido pela pessoa; nulo até concluir o cadastro. |
| `telegram_chat_id` | Destino da conversa privada para lembretes. |
| `created_at`, `updated_at` | ISO 8601 UTC. |

As tabelas `tasks`, `projects` e `entries` também têm `tenant_id`. `reminders` e `entry_links` herdam o escopo da tarefa ou das entradas relacionadas.

# Relações

- [Telegram](/integrations/telegram.md)
- [Tarefas](/domain/tasks.md)
- [Lembretes](/domain/reminders.md)
- [Projetos](/domain/projects.md)
- [Entradas](/domain/entries.md)
