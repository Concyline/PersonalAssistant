---
type: Operations Guide
title: Commits
description: Padrão de mensagens de commit do workspace — Conventional Commits com emoji antes do tipo.
tags: [operacao, git, commits, workspace]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: zaia-commits
    resource: ../../ZaIA/knowledge/operations/commits.md
    title: Mensagens de commit (ZaIA)
---

# Commits

Resumo do workspace; o conceito completo é o da ZaIA.[^zaia-commits]

```text
<emoji> <tipo>(<escopo>): <descrição>
```

| Emoji | Tipo | Uso |
| --- | --- | --- |
| ✨ | `feat` | nova funcionalidade |
| 🐛 | `fix` | correção de bug |
| 📝 | `docs` | documentação |
| ♻️ | `refactor` | refatoração sem mudar comportamento |
| ⚡ | `perf` | melhoria de desempenho |
| ✅ | `test` | testes |
| 🔧 | `chore` | manutenção e configuração |
| 🎨 | `style` | formatação |

Mensagens no imperativo, em português, descrevendo o porquê da mudança.
Exemplos: `✨ feat(android): adiciona canal http síncrono pro app`,
`📝 docs: registra o bundle do workspace`.

Regras do workspace:

- **Commit, push, rebase ou merge somente quando Áureo ordenar
  explicitamente.** Documentar não implica commitar.
- A raiz não é repositório git: ao commitar dentro de `ZaIA/`,
  inclua apenas arquivos dela; mudanças à solta na raiz ou em
  `PersonalAssistantApp/` não entram em commit algum até haver decisão
  (ver [questões abertas](../reference/open-questions.md)).
- Mudança de comportamento ou decisão exige, na mesma entrega, a
  atualização do conceito OKF dono e um registro no `log.md` daquele
  bundle.

[^zaia-commits]: Bundle da ZaIA, conceito `operations/commits.md` (status `stable`).
