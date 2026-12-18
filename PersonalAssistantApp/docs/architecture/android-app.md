---
type: Architecture
title: App Android (tela do assistente)
description: Projeto Java/MVVM Android 5.1.1 cuja única tela é o rosto do assistente, integrado via HTTP ao agente eve em produção.
tags: [arquitetura, android, mvvm, java, eve-http]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# App Android (tela do assistente)

Decisão implementada neste diretório (código em `app/`): um app Android **Java + MVVM**
para um tablet antigo com **Android 5.1.1 (API 22)**, cuja interface é **apenas o rosto
do assistente** — fundo azul-escuro, olhos arredondados brilhantes, boquinha e legenda,
no espírito do Pet Face.

Entrada exclusivamente por voz (segurar o rosto): o campo de texto
temporário de teste foi removido em 2026-12-10 a pedido do Áureo, junto
do anel circular e dos arcos laterais ("orelhas") da expressão `OUVINDO`
em `AvatarView`; a boca e a legenda de escuta seguem.

## Estrutura (MVVM)

| Camada | Papel |
| --- | --- |
| `ui/AvatarActivity` | Única tela: tela cheia imersiva, gestos (tocar = carinho; segurar = microfone) e TTS pt-BR. |
| `ui/AvatarView` | Rosto desenhado em Canvas (sem imagens), com piscar e boca animada ao falar. |
| `viewmodel/AssistantViewModel` | Estado e máquina de expressões via `LiveData`; conversa com o repositório. |
| `data/AndroidChannelRepository` | `HttpURLConnection` contra `POST /android/messages` (canal Android síncrono da ZaIA); `conversationId` (UUID) persistido no aparelho. |
| `emotion/EmotionDetector` | Emoção pela fala por palavras-chave; volta ao neutro sozinha. |

## Compatibilidade com API 22

- `minSdk 22`, sem AppCompat (Activity do framework via `ComponentActivity`).
- Dependências AndroidX **pinadas** em versões com `minSdk ≤ 22`:
  `savedstate ≥ 1.4` (lifecycle 2.11) exige API 23 e quebra o alvo.
- Rede só com classes do framework; TLS 1.2 forçado quando o aparelho aceita
  (a Vercel exige TLS 1.2+ e o 5.1 nem sempre o negocia por padrão).
- Sem APIs novas: nada de `java.util.stream`, `String.join` ou `java.time`.

## Integração HTTP com a ZaIA (canal Android)

O app usa o canal Android do agente (`C:\ia\PersonalAssistant\ZaIA\agent\channels\android.ts`,
consultado somente como leitura; nada foi alterado lá por este repositório):

- `POST /android/messages` — síncrono: o servidor aguarda o turno (até 120s) e
  responde `{ok, conversationId, sessionId, deliveryId, outcome, reply, interactions}`.
- Autenticação: `Authorization: Bearer <ANDROID_API_KEY>` (comparação em tempo
  constante no servidor). O tenant — conta proprietária do Telegram — é resolvido
  no servidor; o app nunca envia ID de tenant.
- `conversationId` é um UUID gerado uma vez, persistido no aparelho e reutilizado
  para continuar a mesma conversa; cada envio leva um `idempotencyKey` novo.
- `GET /eve/v1/health` (público) continua sendo o teste de conexão ao abrir.
- Existe `POST /android/conversations/{conversationId}/cancel` no servidor,
  ainda não ligado à UI.
- **Voz do servidor (2026-12-10):** com `voice: true` no pedido, o canal sintetiza
  a resposta (Gemini TTS pt-BR → MP3, mesma voz do Telegram) e devolve
  `audio.dataBase64`; o app toca esse MP3 (`VoiceAudio`/`MediaPlayer`) e usa o
  TTS local só como reserva. Falha de síntese degrada para texto + `audioError`.
- Verificação em 2026-12-10: sem chave, produção responde 401 `unauthorized`;
  com a chave, uma pergunta de agenda retornou HTTP 200, `outcome: handled`,
  reply presente e nenhuma interação.
- **Legenda karaokê e rolável:** a legenda (`activity_avatar.xml`, sem
  `ellipsize`/`maxLines`, altura limitada a 168dp com scrollbar vertical)
  rola acompanhando a fala e destaca as palavras já ditas (negrito, 19sp
  sobre a base de 17sp) e a atual (negrito, 21sp, cor `0xFFFFD98A`), tudo
  na `AvatarActivity` por polling (~180ms): com o MP3 usa posição/duração
  reais do `MediaPlayer`; com o TTS local (sem callback de palavra na
  API 22), estima a fração pelo tempo decorrido (~15 caracteres/s). A
  sincronia palavra a palavra ainda não foi conferida em fala real no
  tablet — segue `draft`.

### Protótipo de acionamento por voz (branch `personalização`)

- `WakeWordService` em primeiro plano (`START_STICKY`, notificação permanente
  e `BootReceiver`) mantém o Vosk offline (modelo pequeno pt em
  `/sdcard/vosk-pt`, ainda **não** empacotado no APK) ouvindo em repouso,
  com o app aberto ou fechado. A gramática tem **só a palavra de comando
  “escuta”** (`escuta`/`escute` + `[unk]`), pedido do Áureo em 2026-12-17
  substituindo a lista inicial de 30 verbos — o log do Vosk confirma a
  gramática enxuta e o acionamento por “escute”.
- A palavra de acionamento **só chama a atenção**: o serviço pausa o Vosk,
  abre a `AvatarActivity` já escutando (extra `AUTO_LISTEN`) e o comando é
  **gravado pelo gravador próprio** (`WavCommandRecorder`, WAV PCM no
  aparelho, sem abrir o reconhecedor do Google) e enviado em base64 no
  mesmo `POST /android/messages`; o servidor transcreve (Groq Whisper,
  campo `transcript` na resposta) e processa a Zaia. O reconhecedor do
  Google ficou só como reserva para falha de inicialização do gravador.
  Fim da resposta/falha retomam o repouso (1,5s de atraso para liberar o
  microfone); fragmentos de 1 letra do caminho de reserva são ignorados.
  **“Parar” aborta:** durante a gravação, o gravador roda no mesmo fluxo
  de áudio um reconhecedor só de `parar` (modelo compartilhado, confiança
  ≥0,45): se o usuário falar “parar”, a gravação é descartada sem envio e
  volta ao repouso. Durante a resposta falada, o detector volta a ouvir
  no envio: “escuta” interrompe TTS/MP3 na hora (barge-in) e abre nova
  escuta — um “parar” em seguida aborta essa gravação. Rede de segurança:
  transcrição exatamente “parar” no servidor devolve “Entendido, parei.”
  sem rodar turno.
- Log persistente próprio (`logging/AppLog`): arquivo
  `files/logs/zaia.log` no aparelho (rotação de 1 MB, 3 arquivos),
  espelhado no logcat, registrando acionamentos, gravações, envios,
  respostas e erros para melhoria contínua a partir dos testes do Áureo.
- Avatar por estado (pedido do Áureo): em `OUVINDO` (legenda
  “Ouvindo…”), olhos maiores e inclinados para dentro, olhar para baixo
  em direção a quem fala e boca entreaberta que reage ao nível real da
  voz do gravador (`listenLevel` por RMS), com varredura do olhar,
  inclinação sutil da cabeça e ondinhas sonoras dos lados; em
  `PENSANDO` (legenda “Enviando seu áudio…” enquanto a Zaia processa),
  olhos assimétricos com olhar para cima/esquerda e boca de lado.
- Olhos: sonolência sem interação e piscada espontânea passaram a 10
  minutos (de 3min e ~3–7s), a pedido do Áureo.
- **Pendente, segue `draft`:** teste com a voz do Áureo de ponta a ponta
  (acionamento → comando → Vercel → resposta) — um ciclo ambiente já
  gravou, transcreveu no servidor, respondeu e retomou o repouso —,
  acionamento com o app fechado, reboot, e empacotamento do modelo. Falsos disparos
  com TV/conversa foram observados na lista antiga de 30 verbos e seguem
  possíveis quando “escuta” aparece na fala ambiente.

## Limitações conhecidas

- Tools com aprovação pausam o turno (`interactions` não vazio na resposta):
  o rosto fica confuso e pede confirmação no Telegram; aprovar pela tela é
  evolução futura. O endpoint de cancelamento do servidor ainda não está ligado.
- Voz depende do reconhecedor/TTS pt-BR do aparelho; sem ele, a legenda avisa.

Build de debug e testes de unidade (`EmotionDetectorTest`) verificados em
2026-12-10 com Gradle 9.6.0/AGP 9.5.3; o APK declara `minSdkVersion 22`. No
mesmo dia o APK (já com o cliente do canal Android) foi instalado e aberto num
AVD Android 5.1.1/API 22 (`PersonalAssistantApp_API22`, perfil Nexus 7): o rosto
renderiza, o toque vira “apaixonado” e o long-press abre o reconhecimento de voz
(que, sem voz no emulador, cai no estado triste com legenda). O contrato HTTP
foi verificado do host contra produção e, no mesmo dia, de dentro do emulador:
o teste de instrumentação `AndroidChannelRepositoryTest` chamou a Zaia pelo
repositório real do app e recebeu reply (sem erro e sem interação pendente) —
depois da voz do servidor, o mesmo teste também exige o MP3 retornado.
A captura por voz é a única etapa não exercitada. Nada disso é `verified`:
falta revisão humana e o teste no tablet real.
