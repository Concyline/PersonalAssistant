# PersonalAssistant (workspace)

Este diretório é o **workspace** que reúne dois subprojetos: o agente
ZaIA (`ZaIA/`, TypeScript/eve, git próprio) e o app Android
(`PersonalAssistantApp/`, Java/MVVM). A raiz **não** é um repositório
git. Antes de implementar qualquer coisa, leia o bundle OKF da área
certa — não carregue os três bundles inteiros.

## Comece aqui

1. [`docs/AGENTS.md`](docs/AGENTS.md) — bundle **OKF v0.3** da raiz
   (workspace como um todo). Leia esse índice primeiro e abra apenas o
   conceito necessário.
2. Conceito certo, bundle certo:
   - Cérebro/servidor, domínio, Telegram/Alexa/Android (canal),
     deploy e migrações → [`ZaIA/knowledge/index.md`](ZaIA/knowledge/index.md)
     (OKF v0.2) e, para código, os guias locais `ZaIA/agent/AGENTS.md`,
     `ZaIA/lib/AGENTS.md` e `ZaIA/db/AGENTS.md`.
   - App Android (tela, MVVM, build) →
     [`PersonalAssistantApp/docs/AGENTS.md`](PersonalAssistantApp/docs/AGENTS.md)
     (OKF v0.3) e [`PersonalAssistantApp/AGENTS.md`](PersonalAssistantApp/AGENTS.md).
3. Pendências que bloqueiam decisões: [questões abertas](docs/reference/open-questions.md).
   Não as resolva por suposição.

## Convenções (resumo; a fonte é o bundle de cada área)

- Todo conceito OKF é um `.md` com frontmatter YAML e `type`
  obrigatório. Na raiz e no PersonalAssistantApp, `AGENTS.md` de cada
  diretório é o índice do bundle; na ZaIA v0.2, `index.md` é o nome
  reservado. Ver [`docs/architecture/okf-knowledge.md`](docs/architecture/okf-knowledge.md).
- Não duplique fatos entre bundles: altere o conceito dono e linke os
  demais. Ao mudar comportamento ou decisão, atualize o conceito
  correspondente e registre no `log.md` daquele bundle na mesma entrega.
- Segredos nunca entram em arquivo versionado: apenas nomes de
  variáveis de ambiente (ex.: `ANDROID_API_KEY`, `OPENCODE_GO_API_KEY`).
- `status: draft` = não revisado; `verified` só entra após revisão
  humana real. Não declare como verificado o que não foi testado
  (captura de voz no tablet real segue pendente).
- Commits: Conventional Commits com emoji antes do tipo; commit/push/
  merge somente quando Áureo ordenar explicitamente. Preserve mudanças
  não commitadas existentes (confira `git status` dentro de `ZaIA/`).
- Artefatos gerados (`.gradle/`, `build/`, `node_modules/`, `.output/`,
  `.eve/.workflow-data/`) não se documentam nem se versionam.

## Comunicação

- Trate o usuário por **Áureo** e responda em português (pt-BR).
- Seja direto: diga o que fez, onde e por quê. Declare incerteza quando
  existir; não invente fatos, caminhos ou APIs.
