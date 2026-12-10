---
type: Product Vision
title: Visão de produto do workspace
description: O workspace PersonalAssistant reúne o agente ZaIA e o app Android como um único assistente pessoal em português.
tags: [produto, visao, workspace, rotina, segundo-cerebro]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: zaia-vision
    resource: ../../ZaIA/knowledge/product/vision.md
    title: Visão e escopo da ZaIA
  - id: android-app
    resource: ../../PersonalAssistantApp/docs/architecture/android-app.md
    title: App Android (tela do assistente)
---

# Visão de produto do workspace

O **PersonalAssistant** é um assistente pessoal conversacional, em
português brasileiro, que mora onde a pessoa já está e funciona como
**rotina + segundo cérebro** no mesmo lugar:

- **Rotina:** tarefas, prazos, prioridades, lembretes e agenda.
- **Segundo cérebro:** ideias, notas, decisões, resumos, referências,
  projetos e vínculos entre tudo isso.

Cada conta tem cadastro e espaço de dados próprios (isolamento por
tenant). A conversa é individual e privada; não há grupos no v1.[^zaia-vision]

## Um assistente, duas faces

| Face | Componente | Papel |
| --- | --- | --- |
| Cérebro/servidor | **ZaIA** (`ZaIA/`) | Agente eve em produção: recebe de todos os canais, decide com tools tipadas e persiste no Turso. Continua sendo a fonte única de verdade dos dados. |
| Face física | **PersonalAssistantApp** (`PersonalAssistantApp/`) | Rosto do assistente num tablet antigo com Android 5.1.1: exibe, ouve e fala, mas não "pensa" — delega tudo à ZaIA por HTTP.[^android-app] |

Canais da mesma ZaIA: **Telegram** (principal, multiusuário), **Android**
(app, tenant da conta proprietária) e **Alexa** (voz, conta proprietária
autorizada). Trocar de canal não troca de memória: o que nasce no app
aparece no Telegram e vice-versa.[^zaia-vision]

## Problema

Capturar uma tarefa/ideia e revê-la depois exigem vários aplicativos
desconectados. O objetivo é uma ferramenta de uso diário — capturar em
menos de ~10 segundos, não perder lembretes e manter o conhecimento
disponível depois de qualquer deploy.

## Princípios

1. **Captura rápida:** texto ou voz viram tarefa, lembrete ou entrada
   com o mínimo de perguntas.
2. **Privacidade por tenant:** dados de uma conta nunca são visíveis
   para outra; o canal autentica quem fala.
3. **Conversa, não formulário:** o agente pergunta o que falta.
4. **Ações destrutivas pedem confirmação** explícita.
5. **O agente não é ambiente de programação:** não executa código nem
   cria arquivos do projeto em runtime.

[^zaia-vision]: Bundle da ZaIA, conceito `product/vision.md` (status `stable`).
[^android-app]: Bundle do PersonalAssistantApp, conceito `architecture/android-app.md` (status `draft`).
