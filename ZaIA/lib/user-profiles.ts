import { getDb } from "./db";
import { nowIso } from "./time";

export function getLegacyOwnerTenantId(): string {
  const tenantId = process.env.TELEGRAM_LEGACY_OWNER_ID?.trim();

  if (!tenantId) {
    throw new Error(
      "TELEGRAM_LEGACY_OWNER_ID não está configurada. Configure o ID da conta proprietária do Telegram para transferir os dados legados.",
    );
  }

  if (!/^\d+$/.test(tenantId)) {
    throw new Error(
      "TELEGRAM_LEGACY_OWNER_ID deve conter somente dígitos do ID da conta proprietária do Telegram.",
    );
  }

  return tenantId;
}

export const LEGACY_UNASSIGNED_TENANT_ID = "__legacy_unassigned__";

export interface UserProfile {
  tenant_id: string;
  preferred_name: string | null;
  telegram_chat_id: string | null;
}

function rowToUserProfile(row: Record<string, unknown>): UserProfile {
  return {
    tenant_id: String(row.tenant_id),
    preferred_name:
      row.preferred_name === null ? null : String(row.preferred_name),
    telegram_chat_id:
      row.telegram_chat_id === null ? null : String(row.telegram_chat_id),
  };
}

async function moveLegacyDataToOwner(
  tx: Awaited<ReturnType<ReturnType<typeof getDb>["transaction"]>>,
  ownerTenantId: string,
): Promise<void> {
  for (const table of ["tasks", "projects", "entries"] as const) {
    await tx.execute({
      sql: `UPDATE ${table}
            SET tenant_id = ?
            WHERE tenant_id = ?`,
      args: [ownerTenantId, LEGACY_UNASSIGNED_TENANT_ID],
    });
  }
}

export async function ensureTelegramUserProfile(
  telegramUserId: string,
  telegramChatId: string,
): Promise<UserProfile> {
  if (!/^\d+$/.test(telegramUserId)) {
    throw new Error("Não foi possível identificar o usuário do Telegram.");
  }

  if (!telegramChatId.trim()) {
    throw new Error("Não foi possível identificar a conversa do Telegram.");
  }

  if (telegramChatId !== telegramUserId) {
    throw new Error("O cadastro só pode ser feito na conversa privada da conta.");
  }

  const db = getDb();
  const tx = await db.transaction("write");

  try {
    const ownerTenantId = process.env.TELEGRAM_LEGACY_OWNER_ID?.trim()
      ? getLegacyOwnerTenantId()
      : null;

    if (ownerTenantId && telegramUserId === ownerTenantId) {
      await moveLegacyDataToOwner(tx, ownerTenantId);
    }

    const at = nowIso();
    await tx.execute({
      sql: `INSERT INTO user_profiles
              (tenant_id, preferred_name, telegram_chat_id, created_at, updated_at)
            VALUES (?, NULL, ?, ?, ?)
            ON CONFLICT(tenant_id) DO UPDATE SET
              telegram_chat_id = excluded.telegram_chat_id`,
      args: [telegramUserId, telegramChatId, at, at],
    });

    const result = await tx.execute({
      sql: `SELECT tenant_id, preferred_name, telegram_chat_id
            FROM user_profiles
            WHERE tenant_id = ?`,
      args: [telegramUserId],
    });
    const row = result.rows[0];

    if (!row) {
      throw new Error("Não foi possível carregar o cadastro do usuário.");
    }

    await tx.commit();
    return rowToUserProfile(row as Record<string, unknown>);
  } catch (error) {
    await tx.rollback();
    throw error;
  }
}

export async function getUserProfile(
  tenantId: string,
): Promise<UserProfile | null> {
  const result = await getDb().execute({
    sql: `SELECT tenant_id, preferred_name, telegram_chat_id
          FROM user_profiles
          WHERE tenant_id = ?`,
    args: [tenantId],
  });
  const row = result.rows[0];

  return row ? rowToUserProfile(row as Record<string, unknown>) : null;
}

export async function updatePreferredName(
  tenantId: string,
  preferredName: string,
): Promise<UserProfile> {
  const normalizedName = preferredName.trim().replace(/\s+/g, " ");

  if (!normalizedName || normalizedName.length > 60) {
    throw new Error("O nome preferido deve ter entre 1 e 60 caracteres.");
  }

  const at = nowIso();
  await getDb().execute({
    sql: `INSERT INTO user_profiles
            (tenant_id, preferred_name, telegram_chat_id, created_at, updated_at)
          VALUES (?, ?, NULL, ?, ?)
          ON CONFLICT(tenant_id) DO UPDATE SET
            preferred_name = excluded.preferred_name,
            updated_at = excluded.updated_at`,
    args: [tenantId, normalizedName, at, at],
  });

  const result = await getDb().execute({
    sql: `SELECT tenant_id, preferred_name, telegram_chat_id
          FROM user_profiles
          WHERE tenant_id = ?`,
    args: [tenantId],
  });
  const row = result.rows[0];

  if (!row) {
    throw new Error("Não foi possível atualizar o cadastro do usuário.");
  }

  return rowToUserProfile(row as Record<string, unknown>);
}
