---
type: Architecture
title: Visão geral do sistema (workspace)
description: Como Telegram, Alexa e o app Android convergem para o mesmo agente ZaIA e o mesmo Turso.
tags: [arquitetura, workspace, eve, telegram, android, turso]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
sources:
  - id: zaia-overview
    resource: ../../ZaIA/knowledge/architecture/overview.md
    title: Visão geral da arquitetura (ZaIA)
  - id: android-app
    resource: ../../PersonalAssistantApp/docs/architecture/android-app.md
    title: App Android (tela do assistente)
---

# Visão geral do sistema (workspace)

```text
Telegram ── texto/voz ──► POST /telegram/inbound ─► (voz: Groq Whisper → texto)
Alexa ───── voz ────────► POST /alexa (assinatura + allowlist)
Android ─── texto ──────► POST /android/messages (Bearer; síncrono, até 120 s)
                              │
                              ▼
                    Agente eve (ZaIA, Vercel) ── tools tipadas ──► lib/ ──► Turso
                              │                                    ▲
                              └─ resposta em texto (sempre)        │ schedule */15 min
                    Android: opcional voice:true ─► Gemini TTS ─► MP3 (base64)
                    Telegram: modo voz ativo ─► Gemini TTS ─► sendVoice
                    Alexa: texto limpo para o Echo
```

## Como os canais convergem

- **Um agente, um banco.** Os três canais entram no mesmo agente eve, com
  as mesmas tools e a mesma camada de domínio (`ZaIA/lib/`), e persistem
  no mesmo Turso.[^zaia-overview]
- **Tenant por canal.** No Telegram, o tenant é o `message.from.id`
  autenticado (multiusuário). No Android e na Alexa, o tenant resolvido
  no servidor é a conta proprietária do Telegram — por isso o app e o
  Echo compartilham os dados dela, e o app nunca envia ID de tenant.[^android-app]
- **Android é síncrono.** `POST /android/messages` aguarda o turno e
  devolve `{reply, outcome, interactions}`; com `voice: true`, devolve
  também `audio` (MP3 do Gemini TTS) e degrada para texto + `audioError`
  se a síntese falhar.[^android-app] Lembretes proativos seguem só no
  Telegram — push para o app (FCM) está fora do v1.
- **Schedule só no servidor.** A cada 15 minutos, `due-reminders`
  consulta lembretes vencidos no Turso e envia ao Telegram do tenant;
  o tablet apenas exibe o que lhe é enviado numa conversa.[^zaia-overview]

## Limites de segurança (workspace)

- Tools padrão do eve de shell/arquivo/web desligadas no agente de
  produção; tools validam a entrada (Zod), filtram pelo tenant
  autenticado e nunca falam SQL.
- Webhook do Telegram validado por secret com comparação em tempo
  constante; mensagens de grupo são ignoradas.
- O canal Android compara o Bearer pessoal em tempo constante no
  servidor; a chave só existe em env var do servidor e, para o build do
  app, via `-PandroidApiKey`/variável de ambiente — nunca versionada.
- Tools que pedem aprovação pausam o turno: no app, o rosto fica
  confuso e pede confirmação no Telegram (aprovar pela tela é futuro).

## Relações

- Arquitetura interna da ZaIA:
  [`ZaIA/knowledge/architecture/overview.md`](../../ZaIA/knowledge/architecture/overview.md)
- App Android:
  [`PersonalAssistantApp/docs/architecture/android-app.md`](../../PersonalAssistantApp/docs/architecture/android-app.md)
- Domínio canônico: [`ZaIA/knowledge/domain/`](../../ZaIA/knowledge/domain/users.md)

[^zaia-overview]: Bundle da ZaIA, conceito `architecture/overview.md` (status `stable`).
[^android-app]: Bundle do PersonalAssistantApp, conceito `architecture/android-app.md` (status `draft`).
