---
type: Operations Guide
title: Migrações
description: Schema versionado do Turso, runner de migrações e regras de segurança.
tags: [operacao, banco, turso, migracoes]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Migrações

- O schema vive em migrações SQL versionadas (uma pasta de `db/migrations/` no projeto de código), aplicadas por um runner (`scripts/migrate.ts` no projeto de origem).
- Migrações são **append-only**: para mudar algo, cria-se uma nova migração; nunca edite uma já aplicada em produção.
- Antes da versão multiusuário, aplicar a migração multi-tenant preservando os registros: dados legados ficam associados ao tenant proprietário.
- Sintoma clássico de migração faltando: o canal descarta mensagens por “tabela/coluna inexistente”. Aplique as migrações pendentes antes de depurar o canal.
- Sequência segura: backup/conferência → aplicar migrações → [deploy](deployment.md) → verificar webhook e uma conversa real.

## Variáveis de ambiente (apenas nomes)

`TURSO_DATABASE_URL`, `TURSO_AUTH_TOKEN`.
