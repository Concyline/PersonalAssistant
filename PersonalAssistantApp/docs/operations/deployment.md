---
type: Operations Guide
title: Deploy
description: Publicação na Vercel pelo eve, variáveis de ambiente e verificação pós-deploy.
tags: [operacao, deploy, vercel, eve]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Deploy

O deploy é feito na Vercel usando o eve:

```sh
npx eve link --project <projeto> --non-interactive
npx eve deploy --non-interactive --yes
```

## Regras

- Variáveis de ambiente precisam existir no projeto da Vercel; o deploy **não** envia segredos da máquina local para a nuvem. O `.env.local` é só local e é ignorado pelo Git.
- Rode as [migrações](migrations.md) **antes** de publicar uma versão que depende de schema novo.
- Depois do deploy, verifique: rotas sem credencial retornam erro de autenticação (não `200`), e o webhook do Telegram está registrado apontando para a rota pública com o mesmo secret.
- Sem as variáveis do Telegram/Turso, o serviço sobe mas o canal não funciona — confira isso antes de concluir um deploy.

## Critério de aceite

`Ready` no deploy + webhook conferido sem erro + uma conversa privada real recebendo resposta.
