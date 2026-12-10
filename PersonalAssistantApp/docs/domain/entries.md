---
type: Domain Concept
title: Entradas
description: Segundo cérebro: tipos de entrada, tags, busca, vínculos e decisões.
tags: [dominio, entradas, segundo-cerebro, conhecimento]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Entradas

Entrada é a unidade do **segundo cérebro**: uma ideia, nota, decisão ou referência capturada da conversa.

## Operações

- **Criar** a partir da conversa, com título, conteúdo, tipo e tags.
- **Buscar** por texto/tags e **ler** uma entrada específica.
- **Atualizar** título, conteúdo, tipo ou tags.
- **Vincular** entradas entre si (relacionar, mencionar, contradizer).
- **Registrar decisão** como tipo próprio, com contexto datado.

## Regras

- Entradas pertencem ao tenant autenticado e nunca vazam entre contas (ver [Usuários](users.md)).
- Uma entrada pode pertencer a um projeto (ver [Projetos](projects.md)).
- O schema deve permanecer compatível com um futuro exportador OKF, sem inventar esse exportador antes da hora.
- O agente não escreve no bundle de documentação (`docs/`) em runtime: entradas são dados da pessoa, não documentação do projeto.
