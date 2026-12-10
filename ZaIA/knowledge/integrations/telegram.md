---
type: Integration
title: Telegram
description: Canal privado multiusuário, cadastro por conta, webhook, transcrição e respostas texto/voz.
tags: [integracao, telegram, webhook, audio, groq, gemini, tts, multi-tenant]
status: stable
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:03:48Z }
---

# Camadas

| Camada | Arquivo | Papel |
| --- | --- | --- |
| Canal nativo | `agent/channels/telegram.ts` | Conversas privadas, tenant por conta, cadastro e sessão. |
| Rota de áudio | `agent/channels/telegram-audio.ts` | Valida secret, transcreve voz/áudio e encaminha. |
| Perfil | `lib/user-profiles.ts`, `agent/tenant.ts` | Cria o cadastro e propaga o tenant autenticado às tools. |
| Modo de resposta | `agent/channels/telegram.ts`, `lib/response-preferences.ts` | Persiste texto/voz por conta em `telegram_preferences`. |
| Resposta falada | `agent/tools/send_voice_reply.ts`, `agent/tools/return_to_text.ts`, `lib/telegram.ts` | Alterna o modo e envia voz pelo Bot API. |

# Canal nativo

- `botUsername` vem de `TELEGRAM_BOT_USERNAME`.
- Só aceita `chat.type === "private"`.
- Usa `String(message.from.id)` como `tenant_id`; o ID identifica a conta, não o aparelho.
- Não exige allowlist para iniciar cadastro. O webhook continua protegido pelo secret.
- Cria `user_profiles` para IDs novos e pergunta como a pessoa quer ser chamada.
- Dados, projetos e preferências ficam isolados por tenant; grupos e bots são ignorados.
- `/identidade` inicia a edição do nome preferido; também é possível pedir a alteração em linguagem natural.
- `uploadPolicy: "disabled"` em `agent/channels/telegram.ts`: fotos e documentos não chegam ao modelo. A restrição foi adotada com o modelo de emergência sem visão em 2026-12-07; o `deepseek-v4.1-flash` atual aceita imagem no provider, mas reativar uploads é mudança de comportamento separada e exige teste com foto/documento.

# Rota de áudio

- Endpoint: `POST /telegram/inbound`.
- Valida `X-Telegram-Bot-Api-Secret-Token` com `timingSafeEqual` contra `TELEGRAM_WEBHOOK_SECRET_TOKEN`.
- Se a mensagem for privada e não houver `message.voice` nem `message.audio`, encaminha o update sem alteração para `/eve/v1/telegram`; mensagens de grupo são descartadas.
- Se houver áudio:
  1. Verifica conversa privada e remetente humano.
  2. Baixa via `getFile` (limite ~20 MB).
  3. Envia ao Groq com `whisper-large-v3-turbo`, `language=pt`, `temperature=0`.
  4. Reescreve `message.text` com a transcrição (e legenda, se houver).
  5. Remove `voice`/`audio` e encaminha para `/eve/v1/telegram`.
- Falhas avisam no chat com 🎤 e não criam turno vazio.

# Modo de resposta e voz

- O modo inicial e padrão é texto. Um pedido explícito para responder em áudio ativa o modo de voz para aquele usuário do Telegram.
- Enquanto o modo de voz estiver ativo, todas as respostas usam `send_voice_reply`, mesmo que a mensagem atual não repita o pedido. Uma ordem explícita para voltar ao texto desativa o modo.
- O modo fica salvo em Turso, na tabela `telegram_preferences`, e sobrevive a novas sessões e redeploys. Sem registro, o modo é texto.
- Enviar uma mensagem de voz ou apenas mencionar áudio não ativa o modo.
- Se a leitura ou gravação da preferência no banco falhar, o canal falha fechado para texto.
- O Gemini TTS seleciona no catálogo uma voz feminina em pt-BR e gera o áudio no modelo `gemini-3.8-flash-tts`.
- O Gemini retorna WAV; a tool converte para MP3 e o bot envia como mensagem de voz com `sendVoice`. Em caso de sucesso, o turno termina sem duplicar a resposta em texto.
- A ferramenta valida que o envio ocorre na conversa privada do tenant atual e que o modo salvo está em voz.
- A síntese só acontece no modo de voz. No plano gratuito do Google, o texto pode ser usado para melhorar produtos do Google.
- Se a síntese ou o envio falhar, o agente pode dar um fallback textual sem desligar o modo de voz. O áudio não é persistido.

# Webhook

- URL de produção: `https://<projeto>.vercel.app/telegram/inbound`.
- Registrar com `setWebhook`, `secret_token` e `allowed_updates: ["message", "callback_query"]`.
- Conferir com `getWebhookInfo`; `last_error_message` deve ser `null`.
- Se o projeto for renomeado na Vercel, o domínio muda e o webhook quebra.

# Variáveis de ambiente

| Variável | Uso |
| --- | --- |
| `TELEGRAM_BOT_TOKEN` | Bot API, envio e download. |
| `TELEGRAM_BOT_USERNAME` | Canal nativo. |
| `TELEGRAM_WEBHOOK_SECRET_TOKEN` | Validação do webhook. |
| `TELEGRAM_LEGACY_OWNER_ID` | ID do tenant proprietário; necessário para transferir dados legados e compartilhar o tenant com a Alexa atual. |
| `GROQ_API_KEY` | Transcrição de áudio. |
| `GEMINI_API_KEY` | Síntese pelo Gemini TTS enquanto o modo de voz estiver ativo. |

Nunca coloque valores no bundle; apenas nomes.

# Limites

- Apenas conversas privadas são atendidas; o cadastro de novos IDs é aberto a usuários que iniciarem o bot.
- A migração atribui registros antigos ao tenant proprietário na primeira mensagem privada dele; os registros não são apagados.
- Download do Bot API: até 20 MB.
- Groq: até 25 MB por arquivo; timeout local de 30 s.
- Transcrição adiciona ~1–3 s à resposta.
- A síntese tem limite de 4.000 caracteres; a API gratuita está sujeita aos limites de uso do Google.
- A ferramenta verifica o modo salvo antes de cada envio.
- Áudios de entrada e saída não são persistidos no Turso.

# Relações

- [Decisão Telegram](/decisions/0001-telegram.md)
- [Arquitetura](/architecture/overview.md)
- [Deploy](/operations/deploy.md)
- [Troubleshooting](/operations/troubleshooting.md)
