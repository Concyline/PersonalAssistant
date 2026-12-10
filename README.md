# PersonalAssistant — workspace do assistente pessoal

Workspace que reúne os dois lados do assistente pessoal em português
(**rotina + segundo cérebro**, multiusuário por tenant):

| Componente | Onde | O que é |
| --- | --- | --- |
| **ZaIA** | [`ZaIA/`](ZaIA/README.md) | Agente eve (TypeScript) em produção na Vercel: conversa no Telegram, tools de domínio e banco Turso. É o "cérebro"/servidor. |
| **PersonalAssistantApp** | [`PersonalAssistantApp/`](PersonalAssistantApp/README.md) | App Android (Java/MVVM, API 22) cuja única tela é o rosto do assistente num tablet antigo com Android 5.1.1. É a "face" do assistente. |

```text
Telegram ─┐
Alexa ────┼─► ZaIA (eve, Vercel) ─► tools tipadas ─► lib/ (domínio) ─► Turso (libSQL)
Android ──┘        ▲
 app no tablet     └─ schedule a cada 15 min ─► lembretes vencidos ─► Telegram
```

O app Android fala com a ZaIA pelo canal HTTP síncrono
`POST /android/messages` (Bearer pessoal; o tenant é resolvido no servidor
e é o mesmo do Telegram). Alexa também usa o tenant da conta proprietária
autorizada. A conversa é privada por canal; não há grupos no v1.

## Documentação (OKF)

Três bundles OKF coexistem neste workspace — cada um é dono dos seus
conceitos; não copie fatos de um bundle para outro, linke:

| Bundle | Versão | Comece por |
| --- | --- | --- |
| Raiz (este workspace) | OKF v0.3, em [`docs/`](docs/AGENTS.md) | [`docs/AGENTS.md`](docs/AGENTS.md) |
| ZaIA | OKF v0.2, em `ZaIA/knowledge/` | [`ZaIA/knowledge/index.md`](ZaIA/knowledge/index.md) |
| PersonalAssistantApp | OKF v0.3, em `PersonalAssistantApp/docs/` | [`PersonalAssistantApp/docs/AGENTS.md`](PersonalAssistantApp/docs/AGENTS.md) |

O bundle da raiz documenta só o que é do workspace como um todo
(visão integrada, arquitetura integrada, mapa do repositório e este
índice). Domínio, decisões e integrações da ZaIA vivem no bundle dela
(`stable`); o app Android vive no bundle dele (`draft`). Detalhes e
convenções em [`docs/architecture/okf-knowledge.md`](docs/architecture/okf-knowledge.md).

## Rodando cada parte

Pré-requisitos e segredos: só nomes de variáveis de ambiente entram na
documentação — valores ficam em `.env.local` (ZaIA) e nas env vars da
Vercel, nunca em arquivo versionado.

```powershell
# ZaIA (servidor/agente)
cd C:\ia\PersonalAssistant\ZaIA
npm install
npm run db:migrate   # Turso, via .env.local
npm run dev          # TUI do eve
npm test             # testes multi-tenant
npm run typecheck

# PersonalAssistantApp (app Android)
cd C:\ia\PersonalAssistant\PersonalAssistantApp
.\gradlew.bat assembleDebug -PandroidApiKey=<valor de ANDROID_API_KEY do servidor>
.\gradlew.bat testDebugUnitTest
```

## Estado em 2026-12-10

- ZaIA em produção (`https://lumia-assistant.vercel.app`), canal Android
  publicado e contrato HTTP verificado; PersonalAssistantApp compila
  (debug + testes) e o teste de instrumentação contra produção passa.
- Conversa por texto e áudio do servidor foram conferidos no tablet real
  (SM-T280) via campo temporário de teste; a **captura por voz** no tablet
  real segue pendente. Ver
  [questões abertas](docs/reference/open-questions.md).
- A raiz **não** é um repositório git: só `ZaIA/` é. Antes de commitar,
  confirme em qual diretório está e rode `git status` — em 2026-12-10
  havia uma alteração não commitada em `ZaIA/agent/channels/android.ts`.
- Commits seguem Conventional Commits com emoji antes do tipo, e só
  devem ser feitos quando o Áureo ordenar explicitamente. Ver
  [`docs/operations/commits.md`](docs/operations/commits.md).
