import { defineTool } from "eve/tools";
import { z } from "zod";

import { updatePreferredName } from "../../lib/user-profiles";
import { tenantIdFromContext } from "../tenant";

export default defineTool({
  description:
    "Salva ou altera como a pessoa prefere ser chamada. Use no cadastro inicial quando ela informar o nome desejado, ou quando pedir para mudar sua identidade; não invente nem deduza o nome.",
  inputSchema: z.object({
    preferred_name: z
      .string()
      .trim()
      .min(1)
      .max(60)
      .describe("Nome pelo qual a pessoa quer ser chamada."),
  }),
  async execute({ preferred_name }, ctx) {
    const profile = await updatePreferredName(
      await tenantIdFromContext(ctx, { allowIncompleteProfile: true }),
      preferred_name,
    );

    return {
      preferred_name: profile.preferred_name,
      updated: true,
    };
  },
});
