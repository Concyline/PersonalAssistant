---
type: Glossary
title: Glossário
description: Termos de eve, Telegram, OKF e do domínio usados neste projeto.
tags: [referencia, glossario]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Glossário

## Agente e eve

- **eve** — framework em que um agente é um diretório de arquivos (`agent/`) que ele compila e executa.
- **Tool** — função tipada (validada com Zod) que o agente pode chamar; é a única porta entre o modelo e o domínio.
- **Schedule** — rotina periódica do eve que executa sem conversa aberta (ex.: envio de lembretes vencidos).
- **Canal** — adaptador que liga uma superfície externa (Telegram, Alexa, TUI) ao agente.

## Domínio

- **Tenant** — a conta dona dos dados. No Telegram, é o ID autenticado de quem envia; nenhum dado vaza entre tenants.
- **Entrada** — unidade do segundo cérebro: ideia, nota, decisão ou referência capturada da conversa.
- **Due_at** — instante (em UTC) do prazo de uma tarefa ou lembrete.

## OKF

- **Bundle** — conjunto de conceitos Markdown com frontmatter YAML que formam uma base de conhecimento portátil.
- **Conceito** — um arquivo `.md`; o caminho é a identidade do conceito.
- **Divulgação progressiva** — ler o índice primeiro e abrir só o conceito necessário, em vez de carregar o bundle inteiro.
- **`type`** — campo obrigatório do frontmatter que classifica o conceito.
- **`status`** — ciclo de vida do conceito: `draft`, `stable` ou `deprecated`.
- **`verified`** — marca de revisão humana real; ausente significa “não verificado”.
- **`stale_after`** — data a partir da qual o conceito deve ser revisado.
- **`AGENTS.md` (índice)** — neste projeto, substitui o `index.md` canônico do OKF como índice de navegação de cada diretório.
