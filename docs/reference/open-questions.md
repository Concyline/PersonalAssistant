---
type: Open Questions
title: Questões abertas do workspace
description: Decisões pendentes sobre o workspace como um todo; não resolver por suposição.
tags: [referencia, questoes-abertas, workspace]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Questões abertas do workspace

Pendências que são do **workspace** (as de cada subprojeto estão nos
bundles donos). Não resolva nenhuma por suposição.

1. **Versão do OKF da ZaIA.** O bundle dela segue em v0.2 (`index.md`
   canônico, links absolutos na raiz do bundle) enquanto raiz e app
   estão em v0.3 (`AGENTS.md` como índice, links relativos). Migrar a
   ZaIA para v0.3, ou manter duas convenções estáveis? Impacta links,
   índices e qualquer consumidor automático dos três bundles.
2. **Versionamento da raiz e do app.** Só `ZaIA/` é repositório git;
   a raiz (com este bundle) e `PersonalAssistantApp/` não são. Virar
   um monorepo único, manter repos separados ou deixar como está?
   Até decidir, `git status` só vale dentro de `ZaIA/`.
3. **Alteração não commitada em `ZaIA/agent/channels/android.ts`.**
   Em 2026-12-10 havia modificação local não commitada nesse canal
   (áudio do servidor). Revisar e commitar quando o Áureo ordenar;
   conclusões do log da ZaIA sobre o canal Android foram registradas
   quando a mudança entrou em produção, então confira o diff antes de
   documentar novo comportamento.
4. **Captura de voz no tablet real.** Texto (via campo temporário de
   teste) e áudio do servidor foram conferidos no SM-T280, mas o
   reconhecimento de voz no Android 5.1.1 real segue não exercitado —
   o emulador API 22 não tem reconhecedor utilizável. Só remover o
   campo temporário e declarar a voz "funcionando" após esse teste.
5. **Índice de integrações do app.** `PersonalAssistantApp/docs/integrations/AGENTS.md`
   lista Telegram e Alexa, mas o conceito do canal Android mora em
   `architecture/android-app.md`. Criar o conceito em `integrations/`
   ou apenas linkar no índice? Decisão do bundle do app.
6. **Portabilidade dos bundles.** Este bundle linka para arquivos dos
   outros dois por caminho relativo (`../../ZaIA/...`); ele só resolve
   com a árvore do workspace intacta. Se um dia um bundle for
   publicado sozinho, será preciso reescrever ou remover esses links —
   aceitável enquanto os três morarem aqui?
