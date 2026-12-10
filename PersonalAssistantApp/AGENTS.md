# PersonalAssistantApp

Este diretório contém a documentação do projeto (bundle OKF em `docs/`) e o app Android em `app/`. Antes de implementar qualquer coisa, leia o bundle.

## Comece aqui

0. [`../docs/AGENTS.md`](../docs/AGENTS.md) — bundle **OKF v0.3** do workspace (raiz): visão e arquitetura integradas ZaIA + app. Leia-o quando a dúvida atravessar os dois subprojetos.
1. [`docs/AGENTS.md`](docs/AGENTS.md) — índice do bundle **OKF v0.3** deste app (`okf_version` lá dentro). Leia esse índice primeiro e abra apenas o conceito necessário; não carregue o bundle inteiro.
2. Conceitos-chave: [visão](docs/product/vision.md), [escopo](docs/product/scope.md), [arquitetura](docs/architecture/system-overview.md), [convenções OKF](docs/architecture/okf-knowledge.md).
3. Pendências que bloqueiam decisões: [questões abertas](docs/reference/open-questions.md). Não as resolva por suposição.

## Estado

- Todo o bundle está `status: draft` e sem `verified`, derivado do projeto ZaIA em `C:\ia\PersonalAssistant`.
- O app Android existe em `app/` (Java/MVVM, API 22) com build de debug e testes verdes, conectado ao canal Android da ZaIA em produção (contrato HTTP verificado em 2026-12-10 — ver [App Android](docs/architecture/android-app.md)); porém **não** foi testado no tablet 5.1.1 real nem com voz de verdade. Não declare esses dois itens como funcionando até serem verificados.

## Convenções (resumo; a fonte é o bundle)

- Todo conceito em `docs/` é um `.md` com frontmatter YAML e `type` obrigatório; `AGENTS.md` de cada diretório é o índice de navegação, e `docs/log.md` registra as mudanças do bundle.
- Segredos nunca entram em arquivo versionado: apenas nomes de variáveis de ambiente.
- Ao mudar comportamento ou decisão, atualize o conceito correspondente em `docs/` e registre em `docs/log.md` na mesma entrega.
- Commits: Conventional Commits com emoji antes do tipo ([padrão](docs/operations/commits.md)); commit/push/merge somente quando Áureo ordenar explicitamente.

## Comunicação

- Trate o usuário por **Áureo** e responda em português (pt-BR).
- Seja direto: diga o que fez, onde e por quê. Declare incerteza quando existir; não invente fatos, caminhos ou APIs.
