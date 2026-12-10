import type { ToolContext } from "eve/tools";

import { getUserProfile } from "../lib/user-profiles";

export async function tenantIdFromContext(
  ctx: ToolContext,
  options: { allowIncompleteProfile?: boolean } = {},
): Promise<string> {
  const caller = ctx.session.auth.current;
  if (!caller || caller.principalType !== "user") {
    throw new Error("Não foi possível identificar o usuário desta conversa.");
  }

  if (caller.attributes.profile_ready === "false") {
    throw new Error(
      "O cadastro do usuário está indisponível. Não leia nem altere dados até o cadastro funcionar.",
    );
  }

  const configuredTenantId = caller.attributes.tenant_id;
  if (configuredTenantId && typeof configuredTenantId !== "string") {
    throw new Error("A identidade do usuário desta conversa não é válida.");
  }

  if (
    caller.authenticator === "telegram-webhook" &&
    caller.issuer === "telegram"
  ) {
    const match = /^telegram:(\d+)$/.exec(caller.principalId);
    if (
      !match ||
      (typeof configuredTenantId === "string" &&
        configuredTenantId !== match[1])
    ) {
      throw new Error("A identidade do usuário do Telegram não é válida.");
    }

    const tenantId = match[1];
    if (!options.allowIncompleteProfile) {
      const profile = await getUserProfile(tenantId);
      if (!profile?.preferred_name?.trim()) {
        throw new Error(
          "O cadastro ainda não tem nome preferido. Pergunte como a pessoa quer ser chamada e salve com update_identity antes de usar outras ferramentas.",
        );
      }
    }

    return tenantId;
  }

  if (
    caller.authenticator === "alexa-skill" &&
    caller.issuer === "alexa"
  ) {
    if (typeof configuredTenantId !== "string" || !configuredTenantId) {
      throw new Error("A identidade da pessoa na Alexa não é válida.");
    }

    return configuredTenantId;
  }

  if (caller.authenticator === "android" && caller.issuer === "android") {
    if (
      typeof configuredTenantId !== "string" ||
      !/^\d+$/.test(configuredTenantId) ||
      caller.principalId !== configuredTenantId
    ) {
      throw new Error("A identidade do usuário do Android não é válida.");
    }

    if (!options.allowIncompleteProfile) {
      const profile = await getUserProfile(configuredTenantId);
      if (!profile?.preferred_name?.trim()) {
        throw new Error(
          "O cadastro ainda não tem nome preferido. Pergunte como a pessoa quer ser chamada e salve com update_identity antes de usar outras ferramentas.",
        );
      }
    }

    return configuredTenantId;
  }

  return `${caller.issuer ?? caller.authenticator}:${caller.principalId}`;
}
