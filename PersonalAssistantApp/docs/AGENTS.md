---
okf_version: "0.3"
type: Documentation Index
title: PersonalAssistantApp
description: Documentação de produto, arquitetura, domínio, agente, integrações e operação do PersonalAssistantApp.
tags: [documentacao, indice, okf, assistente]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# PersonalAssistantApp — documentação

Este é o **ponto de entrada** da documentação. Por convenção deste projeto, **todos os diretórios usam `AGENTS.md`** como índice de navegação em vez do `index.md` canônico do OKF; esses arquivos são conceitos válidos com `type: Documentation Index`.

> **Estado:** rascunho (`draft`), sem revisão humana (`verified` ausente). O conteúdo foi definido a partir do projeto existente em `C:\ia\PersonalAssistant` (ZaIA, bundle OKF v0.2 em `knowledge/`). O app Android (Java/MVVM, API 22) já existe em `app/` com build de debug e testes passando, conectado ao canal Android da ZaIA em produção (`POST /android/messages`, contrato HTTP verificado); falta o teste de voz/conversa no tablet real. Ver [App Android](architecture/android-app.md) e [questões abertas](reference/open-questions.md).

## Comece por aqui

* [Visão de produto](product/vision.md) — o problema, a promessa e para quem.
* [Escopo](product/scope.md) — o que entra no v1, o que fica fora e critérios de aceite.
* [Visão geral de arquitetura](architecture/system-overview.md) — fluxo Telegram → eve → domínio → Turso.
* [OKF e conhecimento](architecture/okf-knowledge.md) — como este bundle é organizado e mantido.

## Produto

* [Índice de produto](product/AGENTS.md)
* [Visão de produto](product/vision.md) — rotina + segundo cérebro, em português, multiusuário.
* [Escopo do v1](product/scope.md) — limites e critérios de aceite.

## Arquitetura

* [Índice de arquitetura](architecture/AGENTS.md)
* [Visão geral](architecture/system-overview.md) — componentes, fluxo e limites.
* [OKF e conhecimento](architecture/okf-knowledge.md) — formato, convenções e divulgação progressiva.

## Domínio

* [Índice de domínio](domain/AGENTS.md)
* [Usuários](domain/users.md) · [Tarefas](domain/tasks.md) · [Lembretes](domain/reminders.md)
* [Entradas](domain/entries.md) · [Projetos](domain/projects.md) · [Tempo](domain/time.md)

## Agente

* [Índice do agente](agent/AGENTS.md)
* [Instruções-base](agent/instructions.md) — persona e regras de conversa.
* [Ferramentas](agent/tools.md) — tools tipadas de domínio.

## Integrações

* [Índice de integrações](integrations/AGENTS.md)
* [Telegram](integrations/telegram.md) — canal privado multiusuário, áudio e modo voz/texto.
* [Alexa](integrations/alexa.md) — agenda e criação por voz para a conta proprietária autorizada.

## Operação

* [Índice de operação](operations/AGENTS.md)
* [Deploy](operations/deployment.md) · [Migrações](operations/migrations.md) · [Commits](operations/commits.md)

## Referência

* [Índice de referência](reference/AGENTS.md)
* [Glossário](reference/glossary.md) · [Decisões](reference/decisions.md) · [Questões abertas](reference/open-questions.md)

## Convenções deste bundle

- Cada conceito tem frontmatter YAML com `type` obrigatório; detalhes em [OKF e conhecimento](architecture/okf-knowledge.md).
- `status: draft` significa não revisado; `verified` só entra após revisão humana real.
- Segredos nunca entram no bundle: apenas nomes de variáveis de ambiente.
- Ao mudar comportamento, atualize o conceito correspondente e registre em [log.md](log.md) na mesma entrega.
- Histórico de mudanças: [log.md](log.md).
