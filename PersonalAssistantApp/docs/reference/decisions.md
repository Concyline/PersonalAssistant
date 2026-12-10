---
type: Decision Record
title: Decisões
description: Decisões estruturantes herdadas do projeto de origem e o estado de cada uma aqui.
tags: [referencia, decisoes, adr]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Decisões

> Herdadas do bundle OKF v0.2 do projeto ZaIA (`C:\ia\PersonalAssistant\knowledge\decisions\`). Neste diretório são **propostas-alvo** até Áureo confirmar; nenhuma está `verified`.

## ADR-001 — Telegram como canal do v1

**Decisão:** o canal principal é o Telegram, em conversas privadas multiusuário.

**Consequência:** sem frontend próprio no v1; grupos ficam fora. Ver [Telegram](../integrations/telegram.md).

## ADR-002 — Turso (libSQL) como banco

**Decisão:** persistência no Turso, com migrações SQL versionadas e aplicadas antes do deploy.

**Consequência:** multi-tenant e modo voz/texto por usuário vivem no mesmo banco. Ver [Migrações](../operations/migrations.md).

## ADR-003 — Modelo via provider OpenAI-compatible

**Decisão:** modelo servido por um endpoint compatível com OpenAI (no projeto de origem, opencode-go), configurado no código do agente — nunca por nome solto na documentação sem o `package.json` correspondente.

**Estado:** confirmar modelo/provider deste projeto (ver [questões abertas](open-questions.md)).

## ADR-004 — Sem frontend no v1

**Decisão:** a interface é a conversa no Telegram.

**Tensão aberta:** o nome “PersonalAssistantApp” sugere um app; se houver app/frontend, esta decisão precisa ser revista antes de qualquer código (ver [questões abertas](open-questions.md)).

## ADR-005 — Memória geral ainda não implementada

**Decisão:** preferências além do nome preferido e o modo voz/texto são configurações operacionais por usuário; memória geral entre conversas, resumo matinal e revisão noturna ficam para depois do v1.
