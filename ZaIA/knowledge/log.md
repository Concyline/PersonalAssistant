# Histórico do bundle

## 2026-11-19

* **Creation**: Criado o bundle OKF v0.2 em `knowledge/`.
* **Creation**: Adicionados os conceitos de produto, arquitetura, domínio, decisões, integrações e operações.
* **Creation**: `AGENTS.md` raiz virou roteador; criados guias locais em `agent/`, `lib/` e `db/`.
* **Update**: `PLAN.md` e `passo_a_passo.md` receberam aviso de documento histórico.
* **Update**: Movidos `PLAN.md` e `passo_a_passo.md` para `knowledge/references/`, com frontmatter OKF e links atualizados.
* **Creation**: Adicionado `knowledge/operations/commits.md` com Conventional Commits 1.0.0 e emoji por tipo.
* **Update**: `knowledge/index.md` e `knowledge/references/passo-a-passo.md` passaram a apontar para a regra de commits.
* **Update**: Convenção de commits alinhada à máquina (emoji antes do tipo); README, índice e referência histórica ajustados.
* **Creation**: Adicionado o canal Alexa (`agent/channels/alexa.ts`), a verificação de assinatura em `lib/alexa.ts` e o modelo de interação em `docs/alexa-interaction-model.json`.
* **Update**: `knowledge/integrations/alexa.md`, índice, arquitetura e runbook de deploy documentam o canal Alexa; `agent/AGENTS.md` e `lib/AGENTS.md` atualizados.
* **Update**: Modelo Alexa consolidado em `HojeIntent` e `DiaIntent` (com `AMAZON.DATE`); o canal responde os dois direto de `getAgenda()`, sem passar pelo modelo.
* **Creation**: Adicionados `CriarTarefaIntent`/`CriarLembreteIntent` e `lib/voice-schedule.ts`; o canal cria tarefa/lembrete por voz direto no Turso, e o aviso continua no Telegram.
* **Update**: `createTask` passou a criar lembrete automático para `due_at` futuro; `updateTask` move o lembrete pendente e `setReminder` no mesmo horário é idempotente.

## 2026-11-24

* **Creation**: Adicionado `docs/README.md` como índice dos artefatos complementares e ponto de entrada para a documentação canônica em `knowledge/`.
* **Creation**: Adicionada a tool `send_voice_reply`: sob pedido explícito na mensagem atual, sintetiza com Gemini TTS em uma voz feminina pt-BR e envia somente voz pelo Telegram.
* **Update**: A síntese converte WAV para MP3, usa `GEMINI_API_KEY` e documenta o tratamento de dados do plano gratuito do Google.
* **Update**: O modo de saída do Telegram agora persiste por usuário em Turso: começa em texto, muda para voz por ordem explícita e volta a texto somente quando a pessoa pedir.
* **Update**: O Telegram passou a usar `message.from.id` como tenant em conversas privadas; tarefas, lembretes, projetos e entradas agora são isolados por conta.
* **Creation**: Adicionados cadastro automático com nome preferido, edição via `/identidade` e migração `0004_multi_tenant.sql`, que preserva os dados legados no tenant proprietário.
* **Deploy**: Aplicada a migração multi-tenant e publicada a versão de produção em `https://lumia-assistant.vercel.app`; webhook Telegram verificado sem erro.

## 2026-11-30

* **Security**: `agent/agent.ts` passou a usar `defaultTools: false`; `bash`, `read_file`, `write_file`, `edit_file`, `web_fetch` e `web_search` do eve foram desligadas. O tool `agent` é reexportado em `agent/tools/agent.ts` para manter a delegação.
* **Fix**: O canal Alexa resolve o tenant proprietário com `getLegacyOwnerTenantId()` em vez de importar uma constante inexistente; sem `TELEGRAM_LEGACY_OWNER_ID`, responde que não está vinculado. Antes de agendar, verifica se o proprietário tem `telegram_chat_id`.
* **Test**: A limpeza do banco temporário no Windows usa retry, eliminando o `EBUSY` no `npm test`.

## 2026-12-07

* **Update**: `agent/agent.ts` passou a usar `iceman-contributor-free` com `reasoning: "xhigh"` (modelo de emergência); a configuração anterior do `deepseek-v4.1-flash` ficou comentada para restauração futura.
* **Deploy**: Env vars do Telegram, Turso, Groq, Gemini e opencode-go adicionadas à produção na Vercel; SSO/deployment protection desativado; webhook conferido em `/telegram/inbound`.
* **Fix**: Aplicadas as migrações `0005_telegram_rate_limit.sql` e `0007_reminder_claims.sql` no Turso; sem elas o canal Telegram descartava todas as mensagens (`no such table: telegram_rate_limits`).
* **Fix**: O canal Telegram passou a usar `uploadPolicy: "disabled"`, porque o modelo atual não aceita visão e fotos/documentos quebravam a sessão (`model not supported for vision`).
* **Update**: `agent/instructions.md` ganhou a seção **Limites**: o agente não cria arquivos de código nem executa código; trechos de código só como texto explicativo; subagentes herdam os mesmos limites.
* **Docs**: Runbooks de troubleshooting, deploy e migrações atualizados com os sintomas e correções deste dia; `knowledge/integrations/telegram.md` registra o `uploadPolicy`.
* **Docs**: `product/vision.md` e `architecture/overview.md` registram os limites de código; desenvolvimento de software entra explicitamente como fora do v1.

## 2026-12-09

* **Update**: `agent/agent.ts` voltou a usar `deepseek-v4.1-flash` com `reasoning: "high"` (provider opencode-go, contexto de 1M tokens); o `iceman-contributor-free` (`reasoning: "xhigh"`) ficou comentado como modelo de emergência. Chave via `OPENCODE_GO_API_KEY` em `.env.local`, sem mudança de nome da variável.
* **Deploy**: Publicado em produção na Vercel (`dpl_3J6LEC181EdH35UfvKhz9bSaPCn1`, `Ready`, commit `fd8d422`) com `deepseek-v4.1-flash`; `OPENCODE_GO_API_KEY` de `.env.local` gravada em Production via `vercel env add --force`; rotas `/telegram/inbound` e `/alexa` retornam `401` sem secret/assinatura e webhook conferido sem erro.
* **Docs**: Documentação alinhada ao modelo restaurado — nome de exibição DeepSeek V4.1 Flash 1017 (`deepseek-v4.1-flash`, texto e imagem) registrado em README, overview e decisão 0003; `knowledge/integrations/telegram.md` e o comentário em `agent/channels/telegram.ts` corrigidos (`uploadPolicy` segue desabilitada; reativar uploads é mudança separada).

## 2026-12-10

* **Creation**: Adicionado o canal Android (`agent/channels/android.ts`): `POST /android/messages` síncrono com Bearer pessoal (`ANDROID_API_KEY`), sessão `android:<tenant>:<conversationId>` e resposta `{reply, outcome, interactions}`; `POST /android/conversations/:id/cancel` cancela o turno.
* **Update**: `agent/tenant.ts` ganhou o branch `android` espelhando o Telegram (valida `tenant_id`/`principalId` e nome preferido); o token resolve para o tenant proprietário, então Android, Telegram e Alexa compartilham os mesmos dados.
* **Test**: `tests/multi-tenant.test.ts` cobre o tenant Android nos dois sentidos (tarefa criada no app aparece no Telegram e vice-versa) e `npm run typecheck`/`npm test` passam; em `eve dev`, sem token `401`, corpo inválido `400`, cancel sem sessão `404` e mensagem válida `200` com o `reply` real da ZaIA.
* **Docs**: Criado `knowledge/integrations/android.md`; índice, arquitetura, guia de `agent/` e runbook de deploy (nova variável `ANDROID_API_KEY`) atualizados.
* **Deploy**: Publicado em produção (`lumia-assistant-higfi4479-aureo-joses-projects.vercel.app`, `Ready` em `https://lumia-assistant.vercel.app`) com `ANDROID_API_KEY` em Production/Preview via `vercel env add`; rotas Android `401`/`400` sem modelo e Telegram/Alexa seguem `401` sem credencial.
* **Deploy**: Chave `ANDROID_API_KEY` rotacionada (a anterior existia só na Vercel/em memória e se perdeu; builds do app saíam com chave vazia e voltavam 401). Novo valor gravado em Production/Preview via `vercel env add --force` a partir de `ZaIA/.env.local` (ignorado pelo git) e Zaia republicada sem mudança de código (`eve deploy`, deployment `dpl_4YoYbRhqKhwPE7nRbUvJJNxVrHdy`); validação: corpo vazio `400` e mensagem real `200 outcome: handled`.
* **Update**: `speechText()` (canal Android e `send_voice_reply`) remove emoji/pictogramas antes do TTS — a legenda mantém o desenho, a voz não lê mais o nome deles. Síntese principal retornou `HTTP 429` (cota gratuita do Gemini) em 2026-12-11; sem áudio do servidor, o app cai para o TTS local.

## 2026-12-17

* **Update**: Canal Android aceita comando por áudio no mesmo `POST /android/messages`: `audioBase64`/`audioMimeType` (alternativos a `message`) são transcritos com Groq Whisper (`whisper-large-v3-turbo`, `pt`), com remoção de frase de acionamento vazada no início e `transcript` na resposta; limites/erros `400` (grande demais/curto), `502 audio_transcription_failed` e `422 audio_unintelligible`. Conceito em `/integrations/android.md`.
* **Test**: `npm run typecheck` e `npm test` (4 testes) verdes. Ciclo real do app Android (branch `personalização`): WAV gravado no SM-T280 → transcrição retornada no `transcript` → resposta da Zaia → repouso, conferido no log persistente do aparelho.
* **Deploy**: Publicado em produção (`dpl_7yHyYMnc5qnxqEDZPVsjNJWAixrE`, `Ready`, alias `https://lumia-assistant.vercel.app`) via `eve deploy --non-interactive --yes`, sem mudança de variáveis (transcrição reusa a `GROQ_API_KEY` já configurada).
* **Update**: `stripWakePhrase` do canal Android passou a cobrir também “escuta” (a palavra de comando adotada no app em 2026-12-17, ao lado de `escute`); redeploy de produção Ready (`dpl_Epi4amMYwGEDkJb4YMffyPv2ZUF6`, alias `lumia-assistant.vercel.app`) via `eve deploy --non-interactive --yes`, após `npm run typecheck` verde.
* **Update**: Rede de segurança do “parar” no canal Android: transcrição exatamente `parar` não roda turno e devolve `outcome: "stopped"` com a resposta curta “Entendido, parei.” (o abortamento principal é local no app, durante a gravação).
* **Deploy**: Publicado em produção (`dpl_F2eh7oBGeFnfotg6yB9UWgV1Baei`, `Ready`, alias `lumia-assistant.vercel.app`) via `eve deploy --non-interactive --yes`; `npm run typecheck` e `npm test` (4 testes) verdes antes do deploy.
