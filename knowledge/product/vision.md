---
type: Product Vision
title: Visão e escopo da ZaIA
description: Assistente multiusuário em português no Telegram, com dados isolados por conta, rotina e segundo cérebro.
tags: [produto, visao, escopo]
status: stable
generated: { by: opencode/iceman-contributor-free, at: 2026-12-07T19:20:00Z }
sources:
  - id: plan
    resource: ../references/plan.md
    title: Plano de Projeto — Assistente Pessoal
  - id: tutorial
    resource: ../references/passo-a-passo.md
    title: Passo a passo — ZaIA
---

# O que é

A ZaIA é um assistente pessoal que vive no Telegram e ajuda a capturar, organizar, lembrar e conectar informações da vida real. Ela combina duas funções:

1. **Rotina:** tarefas, prazos, lembretes e agenda.
2. **Segundo cérebro:** ideias, notas, decisões, resumos, referências, projetos e vínculos.

O objetivo não é uma demo; é uma ferramenta de uso diário.

# Para quem

Pessoas que conversam individualmente com o bot pelo Telegram. Cada conta tem cadastro e dados próprios; grupos e espaços compartilhados não são atendidos.

# Critérios de sucesso do v1

- Uso diário por duas semanas.
- Capturar uma tarefa leva menos de 10 segundos pelo Telegram.
- Nenhum lembrete combinado é perdido.
- Tarefas e conhecimento sobrevivem a redeploys.
- Nenhum segredo no repositório, na memória ou no histórico da conversa.

# Dentro do v1

| Capacidade | Estado |
| --- | --- |
| Conversa em português no Telegram | Implementado |
| Skill Alexa opcional para agenda e agendamento por voz | Implementado |
| Tarefas com prazo, prioridade e status | Implementado |
| Lembretes e agenda | Implementado |
| Projetos, entradas e vínculos | Implementado |
| Áudio transcrito via Groq | Implementado |
| Deploy na Vercel e banco Turso | Implementado |
| Preferências duráveis entre conversas | **Não implementado** |
| Cadastro e nome preferido por conta | Implementado |
| Isolamento multiusuário no banco | Implementado |
| Resumo matinal e revisão noturna | **Não implementado** |
| Google Calendar / Gmail | Fora do v1 |
| Frontend web | Fora do v1 |
| WhatsApp, finanças e grupos compartilhados | Fora do v1 |
| Desenvolvimento de software (criar arquivos ou executar código) | Fora do v1 |

# Realidade vs. plano

O [Plano de Projeto](/references/plan.md) é aspiracional em alguns pontos. Hoje:

- Existe apenas o schedule `due-reminders`; não existem `morning-digest` nem `evening-review`.
- Não existe `agent/memory/`; preferências gerais ainda não têm memória. O modo de resposta texto/voz do Telegram é uma configuração operacional separada. Veja [0005 — Memória](/decisions/0005-memoria-preferencias.md).
- O áudio recebido é transcrito por uma rota própria com Groq; um pedido explícito ativa o modo de voz do Telegram, que permanece até a pessoa pedir texto. Veja [Telegram](/integrations/telegram.md).

# Princípios

- O modelo não inventa dados: se a tool não retornou, diga que não sabe.
- O agente não é um ambiente de programação: não cria arquivos de código nem executa código; subagentes seguem os mesmos limites.
- Leitura é livre; escrita destrutiva pede confirmação.
- O banco guarda UTC; a conversa mostra `America/Sao_Paulo`.
- O conhecimento deve ser fácil de recuperar, conectar e revisar.

# Relações

- [Arquitetura](/architecture/overview.md)
- [Entradas](/domain/entries.md)
- [Tarefas](/domain/tasks.md)
