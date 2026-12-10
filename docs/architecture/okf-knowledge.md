---
type: Architecture
title: OKF e conhecimento do workspace
description: Como os três bundles OKF do workspace se organizam, quais são suas versões e quem é dono de cada conceito.
tags: [okf, conhecimento, documentacao, workspace]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: okf-spec
    resource: https://github.com/open-knowledge-format/open-knowledge-format
    title: Open Knowledge Format — especificação
  - id: app-okf
    resource: ../../PersonalAssistantApp/docs/architecture/okf-knowledge.md
    title: OKF e conhecimento do projeto (PersonalAssistantApp)
---

# OKF e conhecimento do workspace

O **Open Knowledge Format (OKF)** representa conhecimento como uma
pasta de arquivos Markdown com frontmatter YAML.[^okf-spec] Cada
conceito é um arquivo e o caminho é a sua identidade. Neste workspace
há **três bundles**, um por escopo — eles são complementares, não
cópias:

| Bundle | Caminho | Versão | Índice | Links internos | Estado típico |
| --- | --- | --- | --- | --- | --- |
| Raiz (workspace) | `docs/` | OKF **v0.3** | `AGENTS.md` por diretório | relativos | `draft` |
| ZaIA | `ZaIA/knowledge/` | OKF **v0.2** | `index.md` (nome reservado) | absolutos na raiz do bundle (`/domain/tasks.md`) | `stable` no que existe |
| PersonalAssistantApp | `PersonalAssistantApp/docs/` | OKF **v0.3** | `AGENTS.md` por diretório | relativos | `draft` |

A convenção `AGENTS.md`-como-índice (v0.3) é desvio local documentado
nos bundles v0.3: os arquivos são conceitos válidos com
`type: Documentation Index`.[^app-okf] Não migre a ZaIA para v0.3 sem
decisão registrada — é questão aberta.[^app-okf]

## Quem é dono de quê

| Assunto | Bundle dono | Este bundle faz |
| --- | --- | --- |
| Domínio (usuários, tarefas, lembretes, entradas, projetos, tempo) | ZaIA — `knowledge/domain/` | Linka; não redefine regras |
| Agente ZaIA (instruções, tools, modelo) | ZaIA — `knowledge/` + `agent/instructions.md` | Linka |
| Canais Telegram/Alexa/Android (servidor) | ZaIA — `knowledge/integrations/` | Resume só a convergência |
| Tela/build do tablet | PersonalAssistantApp — `docs/architecture/android-app.md` | Linka |
| Visão/escopo integrados, arquitetura integrada, mapa do repo | **Raiz — `docs/`** | É o dono |
| Decisões | ZaIA — `knowledge/decisions/` (0001–0005); app espelha em `reference/decisions.md` | Linka |

## Convenções (válidas para os três bundles)

```yaml
---
type: Architecture
title: Título curto
description: Uma frase sobre o conceito.
tags: [okf, conhecimento]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: fonte
    resource: https://exemplo.com
    title: Título da fonte
---
```

- `type` é obrigatório e não vazio; o índice raiz carrega `okf_version`.
- `status`: `draft` (não revisado), `stable` (existe e foi revisado),
  `deprecated` (obsoleto; aponte `superseded_by` quando houver).
- `generated.by` usa ator `human:<id>`, `team:<id>`, `process:<id>` ou
  `<producer>/<version>`. `verified` só existe após verificação humana
  real — nunca simular revisão.
- `stale_after` é data absoluta; política destes bundles: 6 meses.
- `index.md`/`log.md` são reservados na convenção v0.2; nos bundles
  v0.3, `AGENTS.md` faz o papel de índice e `log.md` segue reservado.
- Segredos nunca entram: apenas nomes de variáveis de ambiente.

## Adicionar ou atualizar um conceito

1. Identifique o **bundle dono** pelo assunto (tabela acima); um fato
   novo nasce num bundle só e os outros linkam.
2. Escolha o diretório e o nome de arquivo estável, em kebab-case.
3. Crie o frontmatter (`type`, `title`, `description`, `tags`,
   `status`, `generated`, `stale_after`) e um único H1, com seções curtas.
4. Ligue afirmações a fontes por `sources` + notas de rodapé.
5. Atualize o índice do diretório (`AGENTS.md` ou `index.md` conforme o
   bundle) e confira se os links resolvem na convenção daquele bundle.
6. Registre no `log.md` **daquele** bundle, com a data, na mesma entrega.
7. Peça revisão humana antes de `status: stable` ou `verified`.

[^okf-spec]: Especificação do Open Knowledge Format (conceitos, frontmatter, proveniência, ciclo de vida).
[^app-okf]: Convenções detalhadas do bundle v0.3 do PersonalAssistantApp.
