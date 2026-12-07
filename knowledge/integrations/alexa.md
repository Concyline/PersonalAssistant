---
type: Integration
title: Alexa
description: Skill de voz, verificação de assinatura, allowlist e limites do canal Alexa.
tags: [integracao, alexa, voz, skill, ask]
status: stable
generated: { by: opencode/gpt-6-luna, at: 2026-11-24T20:43:09Z }
---

# Camadas

| Camada | Arquivo | Papel |
| --- | --- | --- |
| Canal | `agent/channels/alexa.ts` | Rota `POST /alexa`, intents e resposta em `outputSpeech`. |
| Verificação | `lib/alexa.ts` | Assinatura, `applicationId`, timestamp, allowlist e limpeza para voz. |
| Agendamento | `lib/voice-schedule.ts` | Interpreta data/hora em pt-BR para criar tarefa/lembrete. |
| Skill | `docs/alexa-interaction-model.json` | Modelo de interação para colar no console. |

# Fluxo

1. A Alexa envia um `LaunchRequest`, `IntentRequest` ou `SessionEndedRequest` para `POST /alexa`.
2. O canal valida a assinatura do ASK (`SignatureCertChainUrl` + `Signature-256`/`Signature`), o `applicationId` e o timestamp (150 s).
3. A allowlist compara `session.user.userId` com `ALEXA_ALLOWED_USER_ID`; sem match, responde que o dispositivo não está autorizado.
4. A única conta Alexa autorizada usa o tenant proprietário configurado em `TELEGRAM_LEGACY_OWNER_ID`. Sem essa variável, a Alexa responde que ainda não está vinculada a uma conta do Telegram; não há tenant padrão.
5. `LaunchRequest` e intents de ajuda são respondidos localmente.
6. `HojeIntent` e `DiaIntent` consultam o Turso direto; o slot `query` do `AskZaIAIntent` é enviado para a sessão `alexa:<userId>` e a resposta do agente é limpa e falada.
7. `SessionEndedRequest` encerra o turno com uma despedida; a sessão eve continua para o próximo uso.

Enquanto o canal Alexa compartilhar o tenant proprietário, mantenha uma única conta em `ALEXA_ALLOWED_USER_ID`. Para autorizar outras contas da Alexa, primeiro associe cada uma a um tenant próprio.

# Modelo de voz

- `AskZaIAIntent` captura perguntas livres depois de uma frase de transporte: "pergunte ...", "me diga ...".
- `HojeIntent` e `DiaIntent` respondem direto de `getAgenda()`; não passam pelo modelo, para caber no timeout de voz. `DiaIntent` usa o slot `AMAZON.DATE` para amanhã, sexta etc.
- `CriarTarefaIntent` e `CriarLembreteIntent` usam `AMAZON.SearchQuery` na descrição; `lib/voice-schedule.ts` interpreta a data/hora e o canal cria no Turso sem o modelo.
- Os dois criam a tarefa; o `due_at` futuro gera o lembrete automático no domínio. O aviso é enviado pelo cron ao Telegram; o Echo não fala no horário.
- Antes de criar a tarefa, o canal verifica se o proprietário tem `telegram_chat_id`; sem cadastro no Telegram, pede para abrir o bot em vez de prometer um aviso que não será entregue.
- `AMAZON.SearchQuery` exige carrier phrase; o slot não pode ser a utterance inteira.

# Agendamento por voz

Exemplos aceitos:

- "me lembre de tomar remédio amanhã às 8 horas"
- "me lembre de pagar a conta dia 25 às 9 horas"
- "crie uma tarefa reunião com João na sexta às 14h30"
- "agende academia amanhã de manhã"
- "marque dentista dia 3 de dezembro às 10 horas"
- "me avise daqui a 2 horas"

Padrões interpretados: `hoje`, `amanhã`, `depois de amanhã`, dias da semana, `dia N`, `N de <mês>`, `daqui a N dias/horas/minutos`, `às H`, `H:MM`, `HhMM`, `meio-dia`, `meia-noite`, `de manhã/tarde/noite`. Sem horário, usa 09:00. Sem data, usa hoje ou amanhã, conforme o horário.

# Verificação de assinatura

- A URL do certificado precisa ser `https://s3.amazonaws.com/echo.api/...`.
- A cadeia é validada contra as raízes do Node; o host do leaf precisa cobrir `echo-api.amazon.com`.
- A assinatura do corpo usa `Signature-256` (`RSA-SHA256`) quando presente; senão `Signature` (`RSA-SHA1`).
- O `applicationId` precisa ser igual a `ALEXA_SKILL_ID`.
- O timestamp precisa estar dentro de 150 s.
- `ALEXA_SKIP_SIGNATURE=1` só funciona fora da Vercel/produção; nunca use em deploy.

# Variáveis

| Variável | Obrigatória | Uso |
| --- | --- | --- |
| `ALEXA_SKILL_ID` | Sim | Valida o `applicationId` do request. |
| `ALEXA_ALLOWED_USER_ID` | Sim | Lista de `userId` da Alexa autorizados. |
| `TELEGRAM_LEGACY_OWNER_ID` | Sim | Tenant proprietário que a conta Alexa legada compartilha. |
| `ALEXA_SKIP_SIGNATURE` | Não | Bypass local; ignorado em produção. |

Para descobrir o `userId`, o primeiro request com a allowlist vazia registra o valor no log da Vercel. Copie para `ALEXA_ALLOWED_USER_ID` e faça um novo deploy.

# Usar no Echo

1. Crie a skill no Alexa Developer Console (Custom, pt-BR, Provision your own).
2. Cole `docs/alexa-interaction-model.json` no JSON Editor e faça Build Model.
3. Configure o endpoint HTTPS `https://<projeto>.vercel.app/alexa`.
4. Desligue Deployment Protection para o domínio de produção.
5. Faça deploy e teste no Test tab.
6. Habilite a skill em Development no app Alexa da conta de desenvolvedor.
7. Diga "Alexa, abrir minha zaia".

# Limites

- O ASK espera a resposta em ~8 s; o canal corta o turno em 7 s e devolve um fallback falado.
- O caminho rápido da agenda consulta o Turso direto; o modelo só entra em perguntas livres.
- O agendamento por voz também é direto no Turso; o lembrete entra no cron e é enviado ao Telegram.
- A Alexa já transcreve a fala; o canal não usa o Groq.
- A resposta é `PlainText`, curta e sem markdown/IDs.
- O canal é reativo. Lembretes proativos no Echo exigem Proactive Events (permissão + revisão da Amazon); até lá, os lembretes continuam no Telegram.
- A sessão é `alexa:<userId>` e usa `turnPolicy: "queue"` para não interromper um turno em andamento.
- Skill em Development só aparece na conta de dev ou para testers adicionados.

# Verificação local

- `npm run typecheck`.
- `npm run build`.
- Test tab do console para requests assinados.
- Para `curl` local, `ALEXA_SKIP_SIGNATURE=1` e um payload de `LaunchRequest`; o bypass é ignorado em produção.

# Relações

- [Arquitetura](/architecture/overview.md)
- [Deploy](/operations/deploy.md)
- [Telegram](/integrations/telegram.md)
