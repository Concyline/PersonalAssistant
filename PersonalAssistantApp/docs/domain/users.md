---
type: Domain Concept
title: Usuários
description: Cadastro, nome preferido e isolamento por tenant.
tags: [dominio, usuarios, tenant, privacidade]
status: draft
generated: { by: opencode/muse-ember-1.1-free, at: "2026-12-10" }
stale_after: "2027-06-10"
---

# Usuários

- No primeiro contato em conversa privada, a conta é cadastrada e o agente pergunta como a pessoa quer ser chamada.
- O nome preferido pode ser editado depois (no Telegram, via `/identidade`).
- O tenant é derivado do ID autenticado de quem envia a mensagem (`message.from.id` no Telegram). Tools **nunca** aceitam um ID de tenant como argumento.
- Toda tarefa, lembrete, projeto e entrada pertence a um tenant e só é visível para ele.
- A Alexa, quando habilitada, opera apenas na conta proprietária autorizada (ver [Alexa](../integrations/alexa.md)) — configuração operacional, não visível às demais contas.
