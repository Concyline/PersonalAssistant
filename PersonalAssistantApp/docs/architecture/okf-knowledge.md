---
type: Architecture
title: OKF e conhecimento do projeto
description: Como o Open Knowledge Format organiza este bundle e as convenções de manutenção.
tags: [okf, conhecimento, documentacao]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: okf-blog
    resource: https://cloud.google.com/blog/products/data-analytics/how-the-open-knowledge-format-can-improve-data-sharing
    title: Google Cloud — Introducing the Open Knowledge Format
  - id: okf-spec
    resource: https://github.com/open-knowledge-format/open-knowledge-format
    title: Open Knowledge Format — especificação v0.3
  - id: eve-skills
    resource: https://eve.dev/docs/skills
    title: eve — Skills
---

# O que é OKF

O **Open Knowledge Format (OKF)** representa conhecimento como uma **pasta de arquivos Markdown com frontmatter YAML**. Cada conceito é um arquivo; o caminho é a identidade do conceito. Um conjunto de conceitos forma um **bundle** portátil, versionável e legível por pessoas e agentes, sem SDK, banco ou runtime obrigatórios.[^okf-blog]

Este bundle adota a **v0.3**, que mantém Markdown com frontmatter e acrescenta regras de proveniência, confiança, ciclo de vida e conformidade.[^okf-spec]

## Por que usar OKF neste projeto

1. **Legível sem ferramenta:** qualquer pessoa abre `docs/` no editor.
2. **Versionamento normal:** diffs e revisão funcionam como código.
3. **Divulgação progressiva:** comece pelo índice e abra só o conceito necessário — não carregue o bundle inteiro.
4. **Proveniência:** cada conceito declara quem gerou, quando e, quando aplicável, as fontes.
5. **Frescor:** `stale_after` força revisão de conteúdo que envelhece.

## Estrutura deste bundle

```text
docs/
├── AGENTS.md          # ponto de entrada (metadados do bundle)
├── log.md             # histórico do bundle
├── product/
├── architecture/
├── domain/
├── agent/
├── integrations/
├── operations/
└── reference/
```

> **Convenção do projeto:** o OKF usa `index.md` como nome reservado para listagens de diretório. Neste projeto, `AGENTS.md` desempenha esse papel em todos os níveis, com `type: Documentation Index`. Se um consumidor OKF exigir `index.md`, gere um alias ou exporte o bundle com o nome canônico.

## Convenções de frontmatter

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

Regras:

- `type` é obrigatório e não vazio; o `AGENTS.md` raiz também carrega `okf_version`.
- `status`: `draft` (não revisado), `stable` (existe e foi revisado) ou `deprecated` (obsoleto; aponte `superseded_by` quando houver substituto).
- `generated.by` usa a convenção de ator: `human:<id>`, `team:<id>`, `process:<id>` ou `<producer>/<version>`.
- `verified` só existe após verificação humana real. Não simular revisão.
- `stale_after` é uma data absoluta; a política deste bundle é de 6 meses.
- `sources[].id` é estável e serve de rótulo para notas de rodapé no corpo.
- Extensões específicas do projeto usam prefixo `x-`.
- Segredos nunca entram no bundle: apenas nomes de variáveis de ambiente, nunca valores.

## Tipos usados neste bundle

| Tipo | Uso |
| --- | --- |
| `Documentation Index` | Índice de navegação de um diretório (`AGENTS.md`). |
| `Product Vision` | Problema, promessa, público e princípios. |
| `Scope` | Limites do v1 e critérios de aceite. |
| `Architecture` | Visão estrutural e convenções do bundle. |
| `Domain Concept` | Regra de domínio (usuários, tarefas, lembretes, entradas, projetos, tempo). |
| `Specification` | Contrato comportamental (instruções e ferramentas do agente). |
| `Integration` | Canal ou serviço externo (Telegram, Alexa). |
| `Operations Guide` | Deploy, migrações e commits. |
| `Glossary` | Termos do projeto. |
| `Decision Record` | Decisões com contexto e consequências. |
| `Open Questions` | Pendências e bloqueios. |

## Adicionar um conceito

1. Escolha o diretório e um nome de arquivo estável, em kebab-case.
2. Crie o frontmatter com `type`, `title`, `description`, `tags`, `status`, `generated` e `stale_after`.
3. Escreva o corpo em Markdown, com um único H1 e seções curtas.
4. Ligue afirmações a fontes externas por `sources` e notas de rodapé.
5. Atualize o `AGENTS.md` do diretório (os links devem resolver).
6. Registre a mudança em [`log.md`](../log.md) com a data.
7. Peça revisão humana antes de mudar `status` para `stable` ou adicionar `verified`.

## Relação com o agente

Este bundle documenta o projeto para **humanos e agentes de código**; ele não é despejado no prompt de produção. Procedimentos operacionais sob demanda pertencem a skills do agente quando existirem.[^eve-skills] Preferências e dados de uma pessoa ficam na memória/banco por tenant, nunca neste bundle compartilhado.

[^okf-blog]: O artigo apresenta o OKF como diretório de Markdown com frontmatter YAML, sem SDK ou runtime obrigatório.
[^okf-spec]: A especificação v0.3 define conceitos, frontmatter, index, log, proveniência, confiança, ciclo de vida e conformidade.
[^eve-skills]: O eve carrega skills sob demanda a partir de `agent/skills/`, com descrição e arquivos de referência.
