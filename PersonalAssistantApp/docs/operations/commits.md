---
type: Operations Guide
title: Commits
description: Padrão de mensagens de commit do projeto: Conventional Commits com emoji antes do tipo.
tags: [operacao, git, commits]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Commits

Formato: `<emoji> <tipo>(<escopo>): <descrição>` — imperativo, em português, dizendo o porquê.

| Emoji | Tipo | Uso |
| --- | --- | --- |
| ✨ | `feat` | Nova funcionalidade |
| 🐛 | `fix` | Correção de bug |
| 📝 | `docs` | Documentação |
| ♻️ | `refactor` | Refatoração sem mudança de comportamento |
| ⚡ | `perf` | Melhoria de desempenho |
| ✅ | `test` | Testes |
| 🔧 | `chore` | Manutenção e configuração |
| 🎨 | `style` | Formatação |
| ⏪ | `revert` | Reversão |

Exemplos:

```text
✨ feat(telegram): adiciona lembretes automáticos
🐛 fix(reminders): evita reenvio após marcar sent_at
📝 docs: define a estrutura OKF do bundle
```

Commit, push, rebase ou merge somente quando Áureo ordenar explicitamente.
