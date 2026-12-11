# PersonalAssistantApp — tela do assistente (Android)

App Android **Java + MVVM** cuja interface é **apenas o rosto do assistente**,
inspirado no projeto *Pet Face* (tablet antigo como pet da casa):
fundo azul-escuro, olhos arredondados brilhantes, boquinha e legenda embaixo.
Quem “pensa” é o agente ZaIA em produção (Vercel), falado via HTTP — o tablet só exibe.

- **Compatível com Android 5.1.1 (API 22)** — `minSdk 22`, sem AppCompat, rede com
  `HttpURLConnection` do framework e TLS 1.2 forçado quando disponível.
- **Interações:** tocar no rosto = carinho/acordar; **segurar o rosto = microfone**
  (reconhecimento de voz do sistema, pt-BR); a resposta aparece na legenda e é
  **falada** (TTS pt-BR) com a boca mexendo; a emoção acompanha o texto da resposta
  (desculpa → triste, “uau” → surpreso, “pronto” → feliz) e volta ao neutro sozinha;
  sem interação por ~1 min o rosto fica sonolento.
- **Expressões:** neutro, feliz, curioso, surpreso, triste, bravo, pensando, confuso,
  piscando, apaixonado, sonolento, calor, frio, ouvindo, falando e dormindo.

## Estrutura (MVVM)

```text
app/src/main/java/com/personalassistant/app/
├── model/        Expression, AssistantUiState
├── viewmodel/    AssistantViewModel (LiveData<AssistantUiState>, eventos de fala)
├── ui/           AvatarActivity (única tela), AvatarView (rosto em Canvas),
│                 AssistantViewModelFactory
├── data/         AssistantRepository, AndroidChannelRepository (canal Android
│                 da ZaIA, HTTP síncrono), AgentConfig
└── emotion/      EmotionDetector (palavras-chave da resposta)
```

A Activity observa o estado e repassa gestos; o ViewModel conversa com o
`AssistantRepository`; o repositório fala HTTP síncrono com o **canal Android
da ZaIA** (`POST /android/messages`), que espera o turno terminar e devolve
a resposta pronta no JSON (`reply`).

## Integração com o agente (estado atual)

O app fala com o deployment em produção `https://lumia-assistant.vercel.app`
pelo **canal Android** do agente (`agent/channels/android.ts` em
`C:\ia\PersonalAssistant\ZaIA`, consultado somente como leitura):

| Chamada | Uso |
| --- | --- |
| `POST /android/messages` | Envia `{conversationId, message, idempotencyKey}` e recebe `{reply, outcome, interactions}` |
| `GET /eve/v1/health` | Teste de conexão ao abrir (público) |

- Autenticação: `Authorization: Bearer <ANDROID_API_KEY>` (o servidor compara
  em tempo constante). **O tenant é resolvido no servidor** (conta proprietária
  do Telegram); o app nunca envia ID de tenant.
- O `conversationId` (UUID gerado uma vez) é persistido no aparelho e reutilizado,
  para a conversa continuar na mesma sessão server-side.
- A resposta é síncrona: o servidor aguarda o turno (até 120s) e devolve o
  `reply` pronto; se o turno pausar por interação (ex.: aprovação), o rosto
  fica confuso. Existe ainda `POST /android/conversations/{id}/cancel` no
  servidor, ainda não ligado à UI.
- **Voz do servidor:** o app envia `voice: true` e o canal sintetiza a resposta
  (Gemini TTS pt-BR → MP3, mesma voz do Telegram) devolvendo
  `audio: {mimeType: "audio/mpeg", dataBase64}`; o app toca esse MP3 e só usa o
  TTS local como reserva se o áudio não vier. Se a síntese falhar, o servidor
  devolve só o texto com `audioError: "voice_synthesis_failed"`.
- Verificação do contrato em 2026-12-10: `POST /android/messages` sem token
  retorna 401 `unauthorized`; com a chave, a pergunta de agenda retornou
  HTTP 200 com `outcome: handled` e reply — e, com `voice: true`, MP3 de
  ~70 KB sintetizado em produção.

Inclua a chave no build (ela é o valor da env `ANDROID_API_KEY` do servidor):

```powershell
.\gradlew.bat assembleDebug -PandroidApiKey=SUA_CHAVE
# ou defina a variável de ambiente ANDROID_API_KEY
# ou preencha ZaIA/.env.local (raiz do workspace, ignorado pelo git):
#   ANDROID_API_KEY=SUA_CHAVE
```

Sem nenhuma dessas fontes o build **falha** na configuração (não gera APK com chave vazia).

Sem a chave, o servidor responde 401 e o rosto mostra
“Chave do app recusada (401)…”. A comunicação de dentro do app foi verificada
no emulador API 22 pelo teste de instrumentação `AndroidChannelRepositoryTest`
(pergunta de agenda → reply **e áudio MP3** da Zaia, sem erro); ouvir a voz alto
e a conversa completa pela voz ainda precisam de teste no tablet real
(o emulador API 22 não tem reconhecimento de voz utilizável).

Limites conhecidos:

- Tools que pedem aprovação (ex.: excluir tarefa) pausam o turno
  (`awaiting-input`): o rosto fica confuso e pede para confirmar no Telegram;
  responder aprovações pela tela do tablet é evolução futura.
- Entrada de voz depende do app de reconhecimento pt-BR do aparelho; sem ele, o
  rosto avisa na legenda na primeira tentativa. A saída de voz normal vem do
  servidor (MP3); o TTS local é só reserva.

## Como compilar

Pré-requisitos: JDK 17+ (o Android Studio usa o JBR embutido), Android SDK
com a plataforma 36 instalada.

```powershell
cd C:\ia\PersonalAssistant\PersonalAssistantApp
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

O APK de debug sai em `app\build\outputs\apk\debug\app-debug.apk` e instala
direto no tablet com Android 5.1.1.

## Documentação

A definição do projeto (bundle OKF) está em [`docs/`](docs/AGENTS.md) — comece por
[`AGENTS.md`](AGENTS.md) na raiz. O conceito do app está em
[`docs/architecture/android-app.md`](docs/architecture/android-app.md).
