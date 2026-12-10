---
okf_version: "0.2"
---

# Como usar

Este bundle guarda o conhecimento durável da ZaIA. Leia este índice primeiro e abra apenas os conceitos necessários. Conceitos sem `verified` são não verificados; revise antes de tratar como verdade absoluta.

# Produto

* [Visão e escopo](product/vision.md) - o que é a ZaIA, para quem, critérios de sucesso e o que está fora do v1.

# Arquitetura

* [Visão geral](architecture/overview.md) - fluxo Telegram → eve → Turso, componentes e limites.

# Domínio

* [Usuários](domain/users.md) - cadastro, nome preferido e isolamento por tenant.
* [Tarefas](domain/tasks.md) - o quê e quando; status, prioridade e ciclo de vida.
* [Lembretes](domain/reminders.md) - quando avisar; cron, idempotência e agenda.
* [Entradas](domain/entries.md) - segundo cérebro; tipos, tags, busca e vínculos.
* [Projetos](domain/projects.md) - agrupamento de tarefas e entradas.
* [Tempo](domain/time.md) - UTC no banco, America/Sao_Paulo na borda.

# Decisões

* [0001 — Telegram](decisions/0001-telegram.md) - canal principal do v1.
* [0002 — Turso](decisions/0002-turso.md) - libSQL gerenciado.
* [0003 — Modelo](decisions/0003-modelo-opencode-go.md) - opencode-go/deepseek-v4.1-flash.
* [0004 — Sem frontend](decisions/0004-sem-frontend.md) - o Telegram é a interface.
* [0005 — Memória](decisions/0005-memoria-preferencias.md) - memória geral ainda não implementada; o modo Telegram é uma configuração operacional separada.

# Integrações

* [Telegram](integrations/telegram.md) - canal privado multiusuário, cadastro, transcrição Groq e modo de resposta texto/voz via Gemini TTS.
* [Alexa](integrations/alexa.md) - skill de voz, assinatura, allowlist e limites.
* [Android](integrations/android.md) - canal HTTP síncrono pro app, Bearer pessoal e mesmo tenant do Telegram.

# Operações

* [Deploy](operations/deploy.md) - Vercel, env vars e verificação.
* [Migrações](operations/migrations.md) - schema, runner e Turso.
* [Commits](operations/commits.md) - Conventional Commits com emoji antes do tipo.
* [Troubleshooting](operations/troubleshooting.md) - sintomas, causas e correções.

# Referências históricas

* [Plano de Projeto](references/plan.md) - plano original; pode conter itens aspiracionais.
* [Passo a passo](references/passo-a-passo.md) - tutorial de implementação; pode estar defasado.
