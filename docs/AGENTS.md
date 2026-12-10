---
okf_version: "0.3"
type: Documentation Index
title: PersonalAssistant — workspace
description: Documentação do workspace PersonalAssistant, que integra o agente ZaIA e o app Android PersonalAssistantApp.
tags: [documentacao, indice, okf, workspace, assistente]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# PersonalAssistant — documentação do workspace

Este é o **ponto de entrada** da documentação do workspace. O bundle
documenta apenas o que pertence ao workspace como um todo; cada
subprojeto tem seu próprio bundle OKF, dono dos seus conceitos:

| Bundle | Versão | Dono de |
| --- | --- | --- |
| **Raiz (`docs/`)** — este bundle | OKF v0.3 | visão integrada, arquitetura integrada, mapa do repositório, convenções entre bundles |
| [`ZaIA/knowledge/`](../ZaIA/knowledge/index.md) | OKF v0.2 | produto ZaIA, arquitetura do agente, domínio, decisões, Telegram/Alexa/Android (canais), deploy e migrações — `stable` |
| [`PersonalAssistantApp/docs/`](../PersonalAssistantApp/docs/AGENTS.md) | OKF v0.3 | app Android: tela/MVVM, build, integração HTTP vista do app — `draft` |

> **Estado:** rascunho (`draft`), sem revisão humana (`verified`
> ausente), criado em 2026-12-10 a partir dos bundles e códigos
> existentes. As afirmações sobre cada subprojeto foram conferidas nos
> respectivos bundles/código na data de criação; divergindo daqui, o
> conceito dono do subprojeto vence. Pendências em
> [questões abertas](reference/open-questions.md).

## Comece por aqui

* [Visão de produto](product/vision.md) — o workspace: um assistente, duas faces.
* [Escopo](product/scope.md) — o que cada componente é dono, o que fica fora do v1.
* [Visão geral do sistema](architecture/system-overview.md) — fluxo integrado Telegram/Alexa/Android → eve → Turso.
* [Componentes](architecture/components.md) — tabela dos componentes, stack e comandos de cada um.
* [OKF e conhecimento](architecture/okf-knowledge.md) — como os três bundles coexistem e as convenções de manutenção.

## Produto

* [Índice de produto](product/AGENTS.md)
* [Visão de produto](product/vision.md) — rotina + segundo cérebro em vários canais.
* [Escopo](product/scope.md) — limites por componente e critérios de aceite do workspace.

## Arquitetura

* [Índice de arquitetura](architecture/AGENTS.md)
* [Visão geral do sistema](architecture/system-overview.md) — fluxo integrado e limites entre os componentes.
* [Componentes](architecture/components.md) — ZaIA, PersonalAssistantApp e serviços externos.
* [OKF e conhecimento](architecture/okf-knowledge.md) — bundles, versões e divulgação progressiva.

## Operação

* [Índice de operação](operations/AGENTS.md)
* [Mapa do repositório](operations/repository-map.md) — árvore real (sem gerados), onde rodar cada comando e o estado git.
* [Commits](operations/commits.md) — Conventional Commits com emoji antes do tipo.

## Referência

* [Índice de referência](reference/AGENTS.md)
* [Glossário](reference/glossary.md) · [Questões abertas](reference/open-questions.md)

## Domínio, agente e integrações (bundles donos)

Estes conceitos moram no bundle da ZaIA — aqui ficam só os atalhos:

* Domínio: [usuários](../ZaIA/knowledge/domain/users.md) ·
  [tarefas](../ZaIA/knowledge/domain/tasks.md) ·
  [lembretes](../ZaIA/knowledge/domain/reminders.md) ·
  [entradas](../ZaIA/knowledge/domain/entries.md) ·
  [projetos](../ZaIA/knowledge/domain/projects.md) ·
  [tempo](../ZaIA/knowledge/domain/time.md)
* Integrações: [Telegram](../ZaIA/knowledge/integrations/telegram.md) ·
  [Alexa](../ZaIA/knowledge/integrations/alexa.md) ·
  [Android](../ZaIA/knowledge/integrations/android.md)
* Decisões: [`ZaIA/knowledge/decisions/`](../ZaIA/knowledge/decisions/0001-telegram.md)
  (0001–0005) e o espelho do app em
  [`PersonalAssistantApp/docs/reference/decisions.md`](../PersonalAssistantApp/docs/reference/decisions.md)

## Convenções deste bundle

- Cada conceito tem frontmatter YAML com `type` obrigatório; detalhes em
  [OKF e conhecimento](architecture/okf-knowledge.md).
- Por convenção deste workspace, diretórios usam `AGENTS.md` como índice
  (conceitos com `type: Documentation Index`) em vez do `index.md`
  canônico — exceto o bundle v0.2 da ZaIA, que mantém `index.md`.
- `status: draft` significa não revisado; `verified` só entra após revisão humana real.
- Segredos nunca entram no bundle: apenas nomes de variáveis de ambiente.
- Ao mudar comportamento, atualize o conceito dono no bundle dele e,
  se o fato for do workspace, também este bundle; registre em
  [log.md](log.md) na mesma entrega.
