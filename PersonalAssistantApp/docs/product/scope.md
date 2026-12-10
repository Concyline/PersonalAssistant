---
type: Scope
title: Escopo do v1
description: Limites do v1 do PersonalAssistantApp: o que entra, o que fica fora e critérios de aceite.
tags: [produto, escopo, v1]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Escopo do v1

## Dentro do v1

- Conversas **privadas** e individuais no Telegram, em português, multiusuário (várias pessoas, contas isoladas).
- Cadastro na primeira conversa e nome preferido editável (`/identidade`).
- Tarefas com prazo, prioridade e status; lembretes e agenda (hoje, semana e período).
- Segundo cérebro: entradas (ideias, notas, decisões, referências), busca, atualização e vínculos.
- Projetos agrupando tarefas e entradas.
- Entrada por voz/áudio transcrita em português; modo de resposta texto/voz sob pedido explícito.
- Schedule que envia lembretes vencidos periodicamente, sem conversa aberta.
- Alexa opcional apenas para a conta proprietária autorizada (consultar agenda e criar tarefa/lembrete).

## Fora do v1

- Grupos e compartilhamento de dados entre contas.
- Frontend web/app próprio — ver tensão com o nome “App” em [questões abertas](../reference/open-questions.md).
- WhatsApp, Google Calendar/Gmail, finanças.
- Desenvolvimento de software pelo agente (criar/editar código ou arquivos do projeto em runtime).
- Memória geral de preferências entre conversas, resumo matinal e revisão noturna (planejado, não v1).

## Critérios de aceite

- Mensagem em conversa privada cria a conta na primeira vez e pede o nome preferido.
- Tarefa, lembrete, projeto e entrada criados por uma conta nunca aparecem para outra.
- Um lembrete vencido é enviado uma única vez pelo schedule.
- Excluir uma tarefa pede confirmação antes de apagar.
- Mensagem de voz recebida é transcrita e respondida; áudio não é persistido.
