---
type: Integration
title: Android (HTTP)
description: Canal HTTP síncrono pro app Android; mesmo tenant do Telegram, Bearer pessoal e contrato JSON simples.
tags: [integracao, android, http, bearer, multi-tenant]
status: stable
generated: { by: opencode/muse-ember-1.1-free, at: 2026-12-10T13:18:13Z }
---

# Camadas

| Camada | Arquivo | Papel |
| --- | --- | --- |
| Canal Android | `agent/channels/android.ts` | Rotas HTTP síncronas, auth Bearer, contexto de perfil e sessão por conversa. |
| Tenant | `agent/tenant.ts` | Branch `android`: valida `tenant_id`/`principalId` e o nome preferido, como no Telegram. |
| Perfil | `lib/user-profiles.ts` | Mesmo cadastro do Telegram; nenhum perfil novo é criado pelo canal. |

# Contrato

Base: `https://<projeto>.vercel.app`. Todas as rotas exigem `Authorization: Bearer <ANDROID_API_KEY>`; o segredo fica só na variável de ambiente da Vercel e, no app, no armazenamento protegido do aparelho (Keystore) — nunca no código-fonte versionado.

## Enviar mensagem

`POST /android/messages`

```json
{
  "conversationId": "3f5b8f2e-9b8a-4c1d-9e2f-1234567890ab",
  "message": "quais são minhas tarefas de hoje?",
  "idempotencyKey": "opcional-uuid-por-envio"
}
```

- `conversationId` é gerado pelo app (UUID por conversa), persistido no aparelho e reutilizado em todas as mensagens dela. Nova conversa = novo UUID. O servidor monta o endereço `android:<tenant>:<conversationId>`; o app nunca envia `tenant_id`.
- `message` é texto não vazio de até 8.000 caracteres.
- Alternativa a `message`: `audioBase64` (+ `audioMimeType`, padrão
  `audio/wav`) com o comando gravado no aparelho. O canal transcreve com
  Groq Whisper (`whisper-large-v3-turbo`, `language: pt`, exige
  `GROQ_API_KEY`), remove uma frase de acionamento vazada no início
  (`ei zaia|zaya|saia|escuta|escute`) e processa a transcrição como `message`; a
  resposta `200` inclui `transcript`. Base64 acima de 4.000.000 de
  caracteres é `400`; falha de transcrição é `502
  audio_transcription_failed` e áudio sem fala entendível é `422
  audio_unintelligible`. Transcrição exatamente `parar` (rede de
  segurança para o abortamento local do app) não roda turno: responde
  `outcome: "stopped"`, `reply: "Entendido, parei."`.
- `idempotencyKey` (1–256 caracteres) protege contra reenvio em retry de rede: o mesmo par conversa+chave não roda duas vezes.
- A rota fica em `turnPolicy: "queue"`: mensagens da mesma conversa não se embaralham.

Resposta `200` ao fim do turno:

```json
{
  "ok": true,
  "conversationId": "3f5b8f2e-9b8a-4c1d-9e2f-1234567890ab",
  "sessionId": "wrun_...",
  "deliveryId": "...",
  "outcome": "handled",
  "reply": "Você tem duas tarefas hoje...",
  "interactions": []
}
```

Se o turno parar numa pergunta/aprovação (ex.: excluir tarefa), `interactions` traz o pedido pendente e a resposta volta como texto normal na próxima mensagem da mesma conversa (a opção escolhida casa com o texto digitado).

Erros: `400` corpo/conversa/mensagem inválidos, `401` sem Bearer válido, `502` turno falhou ou agente indisponível, `503` canal não configurado (`ANDROID_API_KEY` ou vínculo do proprietário ausentes), `504` turno passou de 120 s — nesse caso a conversa é preservada e a próxima mensagem continua nela (a resposta tardia pode entrar como contexto).

## Cancelar turno

`POST /android/conversations/:conversationId/cancel` — mesmo Bearer. Retorna `200` com o `outcome` do cancelamento, `202` se o cancelamento foi aceito mas ainda não assentou, `404` se não há sessão ativa para a conversa.

# Autorização e tenant

- O Bearer é pessoal e único: valida contra `ANDROID_API_KEY` com comparação em tempo constante. Sem a variável, o canal responde `503` (fechado).
- Token válido resolve sempre para o tenant proprietário de `TELEGRAM_LEGACY_OWNER_ID` — o mesmo `tenant_id` do Telegram. App Android, Telegram e Alexa leem e gravam os mesmos dados; o que um canal cria, os outros veem.
- O perfil é o mesmo do Telegram: sem nome preferido, as tools de dados ficam bloqueadas até `update_identity` salvar o nome (a mensagem de contexto pede isso ao modelo); falha ao carregar o cadastro bloqueia as tools (`profile_ready=false`).
- Resposta é sempre texto: o contexto do canal manda não usar `send_voice_reply` no Android (a tool já só funciona no Telegram).

# Limites do v1

- Sem push: lembretes proativos continuam saindo só pelo Telegram (cron das schedules); avisar o app exige FCM, fora do v1.
- Voz de entrada no Android entrou em 2026-12-17 (branch `personalização`):
  o app grava WAV no aparelho e envia `audioBase64` neste mesmo POST; a
  transcrição depende de `GROQ_API_KEY` na Vercel (mesma do Telegram).
- Contrato síncrono: o POST espera o turno terminar. Turnos muito longos estouram os 120 s (`504`); o remédio previsto é um endpoint de streaming, mudança separada.
- Token embutido num APK distribuído pode ser extraído por quem tem o aparelho; aceitável no uso pessoal/sideload. Rotacionar = trocar `ANDROID_API_KEY` na Vercel e no app.

# Variáveis de ambiente

| Variável | Uso |
| --- | --- |
| `ANDROID_API_KEY` | Bearer pessoal exigido nas rotas `/android/*`. |
| `TELEGRAM_LEGACY_OWNER_ID` | Tenant proprietário resolvido pelo canal (mesmo do Telegram/Alexa). |
| `GROQ_API_KEY` | Transcrição Whisper do áudio de comando (`audioBase64`); mesma chave do Telegram. |

Nunca coloque valores no bundle; apenas nomes.

# Relações

- [Telegram](/integrations/telegram.md)
- [Alexa](/integrations/alexa.md)
- [Arquitetura](/architecture/overview.md)
- [Deploy](/operations/deploy.md)
