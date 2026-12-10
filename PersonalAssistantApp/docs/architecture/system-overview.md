---
type: Architecture
title: Visão geral do sistema
description: Componentes, fluxo de uma mensagem e limites do PersonalAssistantApp.
tags: [arquitetura, eve, telegram, turso]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: zaia-readme
    resource: C:\ia\PersonalAssistant\ZaIA\README.md
    title: ZaIA — README do projeto de origem
---

# Visão geral do sistema

```text
Pessoa no Telegram
  -> POST /telegram/inbound
     -> (voz/áudio) transcrição com Whisper
     -> canal nativo do eve (só conversas privadas)
        -> agente (modelo) com tools tipadas
           -> camada de domínio (lib)
              -> Turso (libSQL)
  <- respostas em texto ou voz (Gemini TTS, se o modo voz estiver ativo)
Schedule (a cada 15 min) -> lembretes vencidos -> domínio -> Telegram
Alexa (opcional) -> agenda/criação para a conta proprietária autorizada
```

## Componentes

| Camada | Papel |
| --- | --- |
| Canal Telegram | Aceita só conversa privada; usa o ID autenticado de quem envia como tenant; cria o cadastro no primeiro contato. |
| Transcrição | Voz/áudio em português é transcrito antes de virar texto para o agente. |
| Agente (eve) | Persona e regras em `agent/instructions`; chama apenas tools tipadas de domínio. |
| Domínio (`lib/`) | Tarefas, lembretes, projetos, entradas, tempo e identidade. É a única camada que fala com o banco. |
| Turso (libSQL) | Persistência multi-tenant, com migrações versionadas. |
| Schedule | A cada 15 minutos, consulta lembretes vencidos e os envia uma única vez. |
| Alexa (opcional) | Valida assinatura e allowlist; opera somente na conta proprietária autorizada. |

## Limites de segurança

- As tools padrão do eve de shell, arquivo e web ficam **desligadas** no agente de produção; só a delegação entre agentes é reativada explicitamente.
- Tools validam a entrada (Zod) e filtram pelo tenant autenticado; nunca aceitam um ID de tenant como argumento nem falam SQL.
- Webhook do Telegram validado por secret com comparação em tempo constante; mensagens de grupo são ignoradas.
- O agente não cria arquivos de código nem executa código em runtime.

## Stack-alvo

eve 1.x como runtime do agente; modelo via provider OpenAI-compatible; TypeScript + Zod; Turso (libSQL); deploy na Vercel. Detalhes de versão vivem no `package.json` do código, não neste bundle — ver [decisões](../reference/decisions.md).
