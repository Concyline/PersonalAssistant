<h1 align="center">ZaIA 🧠</h1>

<p align="center">
  <strong>Assistente multiusuário no Telegram que organiza a rotina e funciona como um segundo cérebro.</strong><br/>
  Conversa em português, cadastra cada conta e mantém seus dados isolados.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Node.js-26.x-5FA04E?logo=nodedotjs&logoColor=white" alt="Node.js 26" />
  <img src="https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white" alt="TypeScript 7" />
  <img src="https://img.shields.io/badge/agente-eve-000000" alt="eve" />
  <img src="https://img.shields.io/badge/banco-Turso-4FF8D2" alt="Turso" />
  <img src="https://img.shields.io/badge/deploy-Vercel-000000?logo=vercel&logoColor=white" alt="Vercel" />
</p>

---

## ✨ O que é

A **ZaIA** é um agente conversacional que vive no Telegram. Cada conta tem cadastro e espaço de dados próprios. Ela combina duas funções no mesmo lugar:

- **Rotina:** tarefas, prazos, prioridades, lembretes e agenda.
- **Segundo cérebro:** ideias, notas, decisões, resumos, referências, projetos e vínculos entre tudo isso.

O objetivo não é ser uma demo, mas uma ferramenta de uso diário: capturar uma tarefa em menos de 10 segundos, não perder lembretes e manter o conhecimento disponível depois de qualquer deploy.

> Escopo do v1: várias pessoas em conversas privadas individuais, em português. Grupos, frontend web e compartilhamento de dados ficam fora do escopo.

## 🚀 O que ela faz

| Área | Capacidades |
| --- | --- |
| ✅ Tarefas | Criar, listar, atualizar e concluir tarefas com prazo, prioridade e status. |
| ⏰ Lembretes | Agendar avisos, listar, cancelar e consultar a agenda do dia, semana ou período. |
| 🧠 Segundo cérebro | Capturar ideias, notas, decisões e referências; buscar, atualizar e vincular entradas. |
| 📁 Projetos | Agrupar tarefas e conhecimentos por projeto, com status e descrição. |
| 🎤 Áudio | Transcrever mensagens de voz e arquivos de áudio em português antes de responder. |
| 🔔 Proatividade | Um schedule consulta o banco a cada 15 minutos e envia lembretes vencidos. |
| 👤 Identidade | Cadastrar como cada pessoa quer ser chamada e permitir editar o nome com `/identidade`. |
| 🔐 Privacidade | Só conversa privada; tarefas, lembretes e conhecimento são isolados por tenant. |
| 🔊 Alexa | Consultar agenda e criar tarefas/lembretes por voz para a conta proprietária autorizada. |

### 🛠️ 23 ferramentas de domínio + delegação

| Área | Ferramentas |
| --- | --- |
| Tempo | `get_current_datetime`, `local_datetime_to_utc` |
| Tarefas | `create_task`, `list_tasks`, `update_task`, `complete_task`, `delete_task` |
| Lembretes | `set_reminder`, `list_reminders`, `cancel_reminder`, `get_agenda` |
| Projetos | `create_project`, `list_projects`, `update_project` |
| Conhecimento | `create_entry`, `get_entry`, `update_entry`, `search_entries`, `link_entries`, `record_decision` |
| Identidade | `update_identity` |
| Delegação | `agent` |

As tools validam a entrada com Zod, chamam a camada de domínio em `lib/` e nunca falam SQL diretamente. Ações destrutivas, como excluir uma tarefa, pedem aprovação.

As tools padrão do eve — `bash`, `read_file`, `write_file`, `edit_file`, `web_fetch` e `web_search` — ficam desligadas em `agent.ts`; só a delegação `agent` é reativada explicitamente.

## 🧭 Como funciona

```mermaid
flowchart LR
     U[Pessoa no Telegram] -->|texto, foto ou voz| W[POST /telegram/inbound]
     W -->|voz ou áudio| G[Groq Whisper]
     G -->|transcrição| W
     W --> C[Canal nativo do eve]
     C --> A[Agente ZaIA]
      A -->|23 tools tipadas| T[lib/ domínio]
     T --> D[(Turso libSQL)]
     A -->|enquanto modo de voz ativo| V[send_voice_reply]
      V -->|Gemini TTS: voz feminina pt-BR, WAV → MP3| U
    S[Schedule a cada 15 min] -->|lembretes vencidos| T
```

1. O Telegram entrega a mensagem em `POST /telegram/inbound`.
2. Se houver voz ou áudio, a rota baixa o arquivo, transcreve com Groq e reescreve o update como texto.
3. O canal nativo aceita apenas conversas privadas, usa `message.from.id` como tenant e cria o cadastro se for o primeiro contato.
4. A ZaIA pergunta como a pessoa quer ser chamada; as tools filtram tarefas, lembretes, projetos e entradas pelo tenant autenticado.
5. O padrão é texto. Um pedido explícito de áudio ativa voz até você pedir texto novamente; enquanto ativo, a ZaIA envia as respostas como mensagens de voz. O modo fica no Turso e os arquivos de áudio não são persistidos.

## 🧱 Stack

| Camada | Tecnologia |
| --- | --- |
| Runtime do agente | [eve](https://eve.dev) 1.x |
| Modelo | `deepseek-v4.1-flash` (DeepSeek V4.1 Flash 1017) via opencode-go, reasoning `high`, contexto de 1M tokens; entrada de texto e imagem |
| Canais | Telegram privado multiusuário; Alexa opcional para a conta proprietária autorizada |
| Transcrição | Groq `whisper-large-v3-turbo` |
| Voz de saída opcional | Gemini `gemini-3.8-flash-tts` (free tier) |
| Banco | Turso (libSQL) com migrações versionadas |
| Deploy | Vercel |
| Linguagem | TypeScript 7 + Zod |

## 📁 Estrutura do repositório

```text
.
├── agent/
│   ├── agent.ts              # modelo e runtime
│   ├── instructions.md       # persona e regras de uso das tools
│   ├── channels/             # eve, Telegram, Alexa e rota de áudio
│   ├── schedules/            # due-reminders (*/15 * * * *)
│   └── tools/                # 23 tools tipadas com Zod
├── db/
│   └── migrations/           # schema versionado do Turso
├── docs/                     # diagrama do harness e modelo de interação da Alexa
├── lib/                      # domínio: tarefas, lembretes, projetos, entradas e tempo
├── knowledge/                # bundle OKF v0.2 com a documentação durável
├── scripts/
│   └── migrate.ts            # runner de migrações
├── tests/                    # testes automatizados (multi-tenant)
└── package.json
```

## ⚡ Rodando localmente

**Pré-requisitos:** Node.js 26, um banco Turso, um bot no Telegram e, opcionalmente, uma skill Alexa, chaves da Groq (transcrição) e Gemini (resposta falada).

```sh
git clone https://github.com/Concyline/PersonalAssistant.git
cd PersonalAssistant
npm install
```

Crie o `.env.local` (ele é ignorado pelo Git) com:

| Variável | Obrigatória | Uso |
| --- | --- | --- |
| `OPENCODE_GO_API_KEY` | Sim | Acesso ao modelo via opencode-go |
| `TURSO_DATABASE_URL` | Sim | URL `libsql://...` do banco |
| `TURSO_AUTH_TOKEN` | Sim | Token do Turso |
| `TELEGRAM_BOT_TOKEN` | Sim | Bot API: envio, download e webhook |
| `TELEGRAM_BOT_USERNAME` | Sim | Username do bot no canal nativo |
| `TELEGRAM_LEGACY_OWNER_ID` | Sim, se houver dados legados ou Alexa | ID do tenant proprietário; necessário para backfill e para manter Alexa no tenant do proprietário |
| `TELEGRAM_WEBHOOK_SECRET_TOKEN` | Sim | Validação do webhook e do self-fetch |
| `GROQ_API_KEY` | Só para áudio | Transcrição de voz |
| `GEMINI_API_KEY` | Só para resposta falada | Chave do Gemini API (Google AI Studio, free tier) |
| `ALEXA_SKILL_ID` | Só para Alexa | Validação do `applicationId` da skill |
| `ALEXA_ALLOWED_USER_ID` | Só para Alexa | `userId` autorizado; mantenha uma conta enquanto compartilhar o tenant proprietário |
| `ALEXA_SKIP_SIGNATURE` | Só para desenvolvimento local | Bypass local da assinatura; ignorado em produção |

Aplique as migrações e inicie a TUI de desenvolvimento. Para preservar dados antigos, configure `TELEGRAM_LEGACY_OWNER_ID` com o ID da conta proprietária:

```sh
npm run db:migrate
npm run dev
```

Antes de publicar a versão multiusuário, aplique `0004_multi_tenant.sql`. Os registros existentes não são apagados: ficam associados ao tenant proprietário quando essa conta iniciar uma conversa privada com o bot.

Para usar o Telegram em produção, registre o webhook em `https://<projeto>.vercel.app/telegram/inbound` com o mesmo `secret_token`. Detalhes em [Telegram](knowledge/integrations/telegram.md).

## ☁️ Deploy

O deploy é feito na Vercel pelo eve:

```sh
npx eve link --project <projeto> --non-interactive
npx eve deploy --non-interactive --yes
```

Produção atual: [lumia-assistant.vercel.app](https://lumia-assistant.vercel.app), com `deepseek-v4.1-flash` (deploy Ready em 2026-12-09).

As variáveis de ambiente precisam existir no projeto da Vercel; o `eve deploy` puxa uma cópia para o `.env.local` local, mas **não** envia segredos locais para a nuvem. O passo a passo completo está em [Deploy](knowledge/operations/deploy.md).

## 🔐 Segurança e privacidade

- Apenas conversas privadas; mensagens de grupos são ignoradas.
- O `message.from.id` autenticado define o tenant; o agente não aceita IDs de tenant em argumentos de ferramentas.
- Cada novo usuário recebe cadastro separado e não pode consultar dados de outras contas.
- Webhook validado com o secret do Telegram usando comparação em tempo constante.
- A Alexa valida assinatura, `applicationId`, timestamp e allowlist; atualmente, a conta autorizada compartilha o tenant proprietário.
- Segredos só em `.env.local` e nas variáveis da Vercel; nunca no repositório.
- O áudio recebido vai ao Groq para transcrição; enquanto o modo de voz estiver ativo, o texto das respostas vai ao Google. No plano gratuito, esse conteúdo pode ser usado para melhorar produtos do Google. Áudios não são armazenados no banco.
- Exclusões exigem confirmação explícita.
- As tools padrão de shell, arquivo e web do eve estão desligadas; o agente não executa comandos nem lê arquivos do projeto.

## 📚 Documentação

O conhecimento durável do projeto vive em [`knowledge/`](knowledge/index.md), um bundle **OKF v0.2**. Comece pelo índice e abra apenas o que precisar.
Os artefatos visuais e de configuração ficam em [`docs/`](docs/README.md).

| Documento | Conteúdo |
| --- | --- |
| [Visão e escopo](knowledge/product/vision.md) | o que é a ZaIA, para quem e o que fica fora do v1 |
| [Arquitetura](knowledge/architecture/overview.md) | fluxo Telegram → eve → Turso e limites |
| [Tarefas](knowledge/domain/tasks.md) · [Lembretes](knowledge/domain/reminders.md) | regras de rotina |
| [Entradas](knowledge/domain/entries.md) · [Projetos](knowledge/domain/projects.md) | segundo cérebro |
| [Usuários](knowledge/domain/users.md) | cadastro, nome preferido e tenants |
| [Telegram](knowledge/integrations/telegram.md) | webhook privado, multiusuário e áudio |
| [Alexa](knowledge/integrations/alexa.md) | consulta de agenda e agendamento por voz, com allowlist |
| [Deploy](knowledge/operations/deploy.md) · [Migrações](knowledge/operations/migrations.md) | operação |
| [Commits](knowledge/operations/commits.md) | Conventional Commits com emoji antes do tipo |

## 🗺️ Status do projeto

| Estado | Itens |
| --- | --- |
| ✅ Implementado | Telegram privado multiusuário (cadastro, identidade, texto, áudio e modo de voz/texto), skill Alexa da conta proprietária, tarefas isoladas por tenant, lembretes, agenda, projetos, entradas, vínculos, decisões, deploy na Vercel e Turso |
| 🚧 Planejado | Memória geral de preferências entre conversas, resumo matinal e revisão noturna |
| ⛔ Fora do v1 | Grupos compartilhados, frontend web, WhatsApp, Google Calendar/Gmail, finanças |

## 🧑‍💻 Commits

O repositório segue [Conventional Commits](knowledge/operations/commits.md) com um emoji antes do tipo:

```text
✨ feat(telegram): adiciona lembretes automáticos
🐛 fix(reminders): evita reenvio após marcar sent_at
📝 docs: atualiza o README de apresentação
```

---

<p align="center">
  Feito com <a href="https://eve.dev">eve</a>, <a href="https://turso.tech">Turso</a>, <a href="https://groq.com">Groq</a>, <a href="https://ai.google.dev/">Gemini API</a> e <a href="https://vercel.com">Vercel</a>.
</p>
