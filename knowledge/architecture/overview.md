---
type: Architecture
title: Visão geral da arquitetura
description: Como Telegram, Alexa, Android, eve, tools e Turso se conectam.
tags: [arquitetura, eve, telegram, turso, vercel]
status: stable
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:03:48Z }
---

# Fluxo

```text
Pessoa no Telegram
  │ texto, foto, documento ou voz
  ▼
POST /telegram/inbound          agent/channels/telegram-audio.ts
  │ voz/áudio → Groq Whisper → texto
  ▼
POST /eve/v1/telegram          agent/channels/telegram.ts
  ▼
Agente eve                      agent/agent.ts + agent/instructions.md
  │ tools tipadas
  ▼
lib/                            camada de domínio
  ▼
Turso (libSQL)                  user_profiles, tasks, reminders, projects, entries

Modo de voz ativo após pedido explícito
  ▼
send_voice_reply                 Gemini TTS (voz feminina pt-BR)
  │ WAV → MP3
  ▼
Telegram Bot API                 sendVoice
```

# Componentes

| Componente | Arquivo | Papel |
| --- | --- | --- |
| Modelo | `agent/agent.ts` | Provider opencode-go, modelo `deepseek-v4.1-flash` (DeepSeek V4.1 Flash 1017; texto e imagem), reasoning `high`, contexto de 1M tokens. O `iceman-contributor-free` (reasoning `xhigh`) está comentado como modelo de emergência. |
| Persona | `agent/instructions.md` | ZaIA: segundo cérebro, rotina, estilo PT-BR e regras de tools. |
| Tools | `agent/tools/*.ts` | 23 tools de domínio + `agent` de delegação; validam entrada e chamam `lib/`. |
| Canal eve | `agent/channels/eve.ts` | Acesso da TUI e de deployments via Vercel OIDC. |
| Canal Telegram | `agent/channels/telegram.ts` | Aceita apenas conversas privadas, usa `message.from.id` como tenant, cadastra a pessoa e persiste o modo de resposta. |
| Canal Alexa | `agent/channels/alexa.ts` | Skill de voz; valida assinatura e responde em texto para o Echo. |
| Canal Android | `agent/channels/android.ts` | HTTP síncrono pro app; Bearer pessoal, tenant proprietário do Telegram e resposta JSON com o `reply` do turno. |
| Rota de áudio | `agent/channels/telegram-audio.ts` | Transcreve voz/áudio e encaminha o update como texto. |
| Preferência de resposta | `lib/response-preferences.ts`, `db/migrations/0003_telegram_preferences.sql` | Persiste modo texto/voz por usuário do Telegram. |
| Perfil e tenants | `lib/user-profiles.ts`, `agent/tenant.ts`, `db/migrations/0004_multi_tenant.sql` | Cadastra o nome preferido e propaga o tenant autenticado para as tools. |
| Resposta falada | `agent/tools/send_voice_reply.ts`, `agent/tools/return_to_text.ts`, `lib/telegram.ts` | Envia áudio MP3 enquanto o modo de voz estiver ativo. |
| Schedule | `agent/schedules/due-reminders.ts` | Cron a cada 15 minutos para lembretes vencidos. |
| Domínio | `lib/*.ts` | Regras de tarefas, lembretes, projetos, entradas e tempo. |
| Schema | `db/migrations/*.sql` | Tabelas e índices versionados. |
| Deploy | Vercel via eve | Build e publicação do agente. |

# Fluxos

## Mensagem de texto

1. O Telegram entrega o update em `/telegram/inbound`.
2. A rota de áudio valida o secret; mensagens de grupo são descartadas.
3. O canal nativo aceita apenas conversa privada e obtém o tenant de `message.from.id`.
4. O canal cria ou carrega o cadastro e pergunta o nome preferido se ainda estiver vazio.
5. As tools obtêm o tenant do contexto autenticado; `lib/` filtra todas as leituras e gravações no Turso.
6. A resposta volta ao Telegram.

## Cadastro e edição de identidade

1. O primeiro contato privado cria `user_profiles` para o ID da conta.
2. A ZaIA pergunta como a pessoa quer ser chamada e salva a resposta com `update_identity`.
3. O nome aparece no contexto de conversas futuras.
4. A pessoa pode pedir a alteração naturalmente ou enviar `/identidade`.

## Mensagem de voz

1. O update chega em `/telegram/inbound` com `message.voice`.
2. A rota baixa o arquivo, envia ao Groq (`whisper-large-v3-turbo`) e recebe o texto.
3. O update é reescrito com `message.text` e sem `voice`/`audio`.
4. O fluxo segue como uma mensagem de texto normal.

## Resposta falada no Telegram

1. A resposta padrão do agente é texto.
2. Um pedido explícito de voz grava `voice` em `telegram_preferences`; uma ordem explícita de texto grava `text`.
3. O modo salvo é incluído no contexto de cada mensagem e persiste por usuário, inclusive após reinícios e redeploys.
4. No modo de voz, Gemini TTS escolhe uma voz feminina pt-BR, gera WAV e a tool converte para MP3; `lib/telegram.ts` envia com `sendVoice`.
5. O envio bem-sucedido encerra o turno sem texto duplicado. Se falhar, há fallback em texto sem mudar o modo salvo.

## Mensagem por voz na Alexa

1. O Echo envia um `IntentRequest` para `POST /alexa`.
2. O canal valida assinatura, `applicationId`, timestamp e allowlist.
3. O slot `query` vira uma mensagem na sessão `alexa:<userId>`.
4. A resposta é limpa para voz e devolvida em `outputSpeech`.
5. A skill Alexa atualmente autorizada usa o tenant proprietário configurado; novos usuários do Telegram recebem tenants independentes.

## Mensagem pelo app Android

1. O app envia `POST /android/messages` com Bearer pessoal e um `conversationId` estável por conversa.
2. O canal valida o token contra `ANDROID_API_KEY`, resolve o tenant proprietário e carrega o mesmo cadastro do Telegram.
3. A mensagem entra na sessão `android:<tenant>:<conversationId>` (`turnPolicy: "queue"`), com o mesmo agente, tools e Turso dos outros canais; a resposta é sempre texto.
4. O canal aguarda o turno (`delivery.result()`, até 120 s) e devolve `{reply, outcome, interactions}`; `POST /android/conversations/:id/cancel` cancela o turno em andamento.
5. Lembretes proativos continuam só no Telegram: push pro app (FCM) está fora do v1.

## Rotina proativa

1. O cron `*/15 * * * *` executa `sendDueReminders()`.
2. A função consulta lembretes vencidos com `sent_at IS NULL` e tarefa aberta.
3. Envia a mensagem ao `telegram_chat_id` registrado para o tenant da tarefa e marca `sent_at`.
4. Falhas são logadas e não interrompem os demais lembretes.

# Limites e decisões

- Telegram permite vários usuários, mas somente em conversas privadas; não há sessão nem dados compartilhados em grupos.
- `message.from.id` é o tenant ID do Telegram; as tools usam o contexto autenticado, não um ID fornecido pelo modelo.
- A conta proprietária padrão recebe os registros legados; novos IDs começam com cadastro separado.
- Telegram é a interface; não há frontend no v1.
- Áudios não são persistidos. Áudio recebido vai ao Groq para transcrição; texto de resposta vai ao Google enquanto o modo de voz estiver ativo.
- Voz de saída usa o Gemini TTS gratuito, tem limite de 4.000 caracteres e está sujeita aos limites de uso do Google.
- No plano gratuito, o conteúdo enviado à síntese pode ser usado pelo Google para melhorar seus produtos.
- O mesmo banco Turso é usado em local, preview e produção.
- Segredos vivem apenas em `.env.local` e nas env vars da Vercel.
- `agent/agent.ts` usa `defaultTools: false`: `bash`, `read_file`, `write_file`, `edit_file`, `web_fetch` e `web_search` do eve estão desligadas. O tool `agent` é reexportado em `agent/tools/agent.ts` para delegação.
- O agente não é um ambiente de programação: não cria arquivos de código nem executa código. Trechos de código são apenas texto explicativo. Subagentes são cópias do agente raiz, herdam esses limites e não recebem o próprio tool `agent`.
- A Alexa é reativa; proatividade no Echo exige Proactive Events.
- Agendamento por voz cria tarefa/lembrete no Turso; o aviso segue no Telegram.
- Toda tarefa com `due_at` futuro cria lembrete automático no mesmo horário.
- O ASK espera a resposta em ~8 s; turnos longos caem no fallback falado.

# Relações

- [Tarefas](/domain/tasks.md)
- [Lembretes](/domain/reminders.md)
- [Entradas](/domain/entries.md)
- [Projetos](/domain/projects.md)
- [Tempo](/domain/time.md)
- [Telegram](/integrations/telegram.md)
- [Alexa](/integrations/alexa.md)
- [Android](/integrations/android.md)
- [Deploy](/operations/deploy.md)
