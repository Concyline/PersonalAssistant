---
type: Domain Concept
title: Projetos
description: Agrupamento de tarefas e entradas por projeto, com status e descrição.
tags: [dominio, projetos]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Projetos

Projeto é o agrupamento que dá contexto a tarefas e entradas.

- Tem título, descrição opcional e status (ativo/concluído/arquivado, conforme a implementação).
- Tarefas e entradas podem ser vinculadas a um projeto; um item sem projeto continua válido.
- Criar, listar e atualizar projetos; só dentro do tenant autenticado (ver [Usuários](users.md)).
- Concluir um projeto não apaga seus itens: eles permanecem consultáveis.
