---
type: Product Vision
title: Visão de produto
description: O que é o PersonalAssistantApp, para quem, e como ele combina rotina e segundo cérebro.
tags: [produto, visao, rotina, segundo-cerebro]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Visão de produto

O **PersonalAssistantApp** é um assistente pessoal conversacional, em português brasileiro, que vive onde a pessoa já está — no v1, o Telegram — e funciona como **rotina + segundo cérebro** no mesmo lugar:

- **Rotina:** tarefas, prazos, prioridades, lembretes e agenda.
- **Segundo cérebro:** ideias, notas, decisões, resumos, referências e projetos, com vínculos entre tudo isso.

Cada conta tem cadastro e espaço de dados próprios (isolamento por tenant). A conversa é individual e privada; não há grupos no v1.

## Problema

Capturar uma tarefa ou ideia e rever depois exigem hoje vários aplicativos desconectados. O objetivo é uma ferramenta de uso diário — não uma demonstração: capturar em menos de ~10 segundos, não perder lembretes e manter o conhecimento disponível depois de qualquer deploy.

## Para quem

Pessoas que querem organizar a rotina e o conhecimento pessoal conversando em português, sem instalar um aplicativo novo nem aprender um sistema de campos fixos.

## Princípios

1. **Captura rápida:** texto ou voz viram tarefa, lembrete ou entrada com o mínimo de perguntas.
2. **Privacidade por tenant:** dados de uma conta nunca são visíveis para outra; o canal autentica quem fala.
3. **Conversa, não formulário:** o agente pergunta o que falta, em vez de exigir um schema da pessoa.
4. **Ações destrutivas pedem confirmação:** excluir ou cancelar exige aceite explícito.
5. **Respostas curtas e úteis:** o agente conversa; não executa código nem cria arquivos do projeto em runtime.

## Sucesso no v1

- Uma pessoa nova é cadastrada, diz como quer ser chamada e consegue criar, listar e concluir a primeira tarefa em minutos.
- Lembretes vencidos chegam sem duplicar, inclusive de madrugada (schedule), sem depender da conversa aberta.
- Uma ideia capturada é recuperável depois por busca e está vinculada ao projeto certo.

> **Origem:** esta visão espelha o produto ZaIA já existente em `C:\ia\PersonalAssistant`. Neste diretório ela é a definição-alvo do v1; o que ainda falta decidir está em [questões abertas](../reference/open-questions.md).
