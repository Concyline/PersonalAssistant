import { getDb } from "./db";
import {
  localDateKey,
  localDayLabel,
  localDayRangeUtc,
  localLabel,
  normalizeInstant,
  nowIso,
} from "./time";
import {
  rowToTask,
  toTaskView,
  type TaskStatus,
  type TaskView,
} from "./tasks";

export interface Reminder {
  id: string;
  task_id: string;
  remind_at: string;
  sent_at: string | null;
  created_at: string;
  task_title: string;
  task_status: TaskStatus;
  remind_local: string;
}

export interface DueReminder extends Reminder {
  telegram_chat_id: string;
  claim_token: string;
}

export interface ListRemindersFilters {
  task_id?: string;
  pending_only?: boolean;
  from?: string;
  to?: string;
  limit?: number;
}

export interface AgendaTask extends TaskView {
  reminders: {
    id: string;
    remind_at: string;
    remind_local: string;
    sent_at: string | null;
  }[];
}

export interface AgendaDay {
  date: string;
  label: string;
  tasks: AgendaTask[];
}

function clampLimit(limit: number | undefined, fallback = 20): number {
  if (limit === undefined) return fallback;
  return Math.min(Math.max(Math.trunc(limit), 1), 50);
}

function clampClaimLimit(limit: number): number {
  if (Number.isNaN(limit)) return 0;
  return Math.min(Math.max(Math.trunc(limit), 0), 50);
}

const REMINDER_CLAIM_LEASE_MS = 10 * 60 * 1000;

function rowToReminder(row: Record<string, unknown>): Reminder {
  return {
    id: String(row.id),
    task_id: String(row.task_id),
    remind_at: String(row.remind_at),
    sent_at: row.sent_at === null ? null : String(row.sent_at),
    created_at: String(row.created_at),
    task_title: String(row.task_title),
    task_status: row.task_status as TaskStatus,
    remind_local: localLabel(String(row.remind_at)),
  };
}

export async function setReminder(
  tenantId: string,
  taskId: string,
  remindAt: string,
): Promise<Reminder> {
  const normalized = normalizeInstant(remindAt, "remind_at");

  if (new Date(normalized).getTime() <= Date.now()) {
    throw new Error("O lembrete precisa estar no futuro.");
  }

  const task = await getDb().execute({
    sql: "SELECT id, status FROM tasks WHERE id = ? AND tenant_id = ?",
    args: [taskId, tenantId],
  });

  const row = task.rows[0];

  if (!row) {
    throw new Error("Tarefa não encontrada.");
  }

  if (row.status !== "open") {
    throw new Error("Só é possível criar lembrete para tarefa aberta.");
  }

  const existing = await getDb().execute({
    sql: `SELECT r.*, t.title AS task_title, t.status AS task_status
          FROM reminders r
          JOIN tasks t ON t.id = r.task_id
          WHERE r.task_id = ? AND t.tenant_id = ?
            AND r.remind_at = ? AND r.sent_at IS NULL
          LIMIT 1`,
    args: [taskId, tenantId, normalized],
  });

  const existingRow = existing.rows[0];

  if (existingRow) {
    return rowToReminder(existingRow as Record<string, unknown>);
  }

  const id = crypto.randomUUID();
  const at = nowIso();

  await getDb().execute({
    sql: `INSERT INTO reminders (id, task_id, remind_at, sent_at, created_at)
          VALUES (?, ?, ?, NULL, ?)`,
    args: [id, taskId, normalized, at],
  });

  const result = await getDb().execute({
    sql: `SELECT r.*, t.title AS task_title, t.status AS task_status
          FROM reminders r
          JOIN tasks t ON t.id = r.task_id
          WHERE r.id = ? AND t.tenant_id = ?`,
    args: [id, tenantId],
  });

  const created = result.rows[0];

  if (!created) {
    throw new Error("Lembrete não encontrado após a criação.");
  }

  return rowToReminder(created as Record<string, unknown>);
}

export async function listReminders(
  tenantId: string,
  filters: ListRemindersFilters = {},
): Promise<Reminder[]> {
  const conditions: string[] = ["t.tenant_id = ?"];
  const args: (string | number)[] = [tenantId];

  if (filters.task_id) {
    conditions.push("r.task_id = ?");
    args.push(filters.task_id);
  }

  if (filters.pending_only !== false) {
    conditions.push("r.sent_at IS NULL");
    conditions.push("t.status = 'open'");
  }

  if (filters.from) {
    conditions.push("r.remind_at >= ?");
    args.push(normalizeInstant(filters.from, "from"));
  }

  if (filters.to) {
    conditions.push("r.remind_at <= ?");
    args.push(normalizeInstant(filters.to, "to"));
  }

  args.push(clampLimit(filters.limit));

  const result = await getDb().execute({
    sql: `SELECT r.*, t.title AS task_title, t.status AS task_status
          FROM reminders r
          JOIN tasks t ON t.id = r.task_id
          WHERE ${conditions.join(" AND ")}
          ORDER BY r.remind_at ASC
          LIMIT ?`,
    args,
  });

  return result.rows.map((row) =>
    rowToReminder(row as Record<string, unknown>),
  );
}

export async function cancelReminder(
  tenantId: string,
  id: string,
): Promise<void> {
  const db = getDb();
  const result = await db.execute({
    sql: `SELECT r.id, r.sent_at
          FROM reminders r
          JOIN tasks t ON t.id = r.task_id
          WHERE r.id = ? AND t.tenant_id = ?`,
    args: [id, tenantId],
  });

  const row = result.rows[0];

  if (!row) {
    throw new Error("Lembrete não encontrado.");
  }

  if (row.sent_at !== null) {
    throw new Error("Este lembrete já foi enviado e não pode ser cancelado.");
  }

  await db.execute({
    sql: `DELETE FROM reminders
          WHERE id = ?
            AND task_id IN (
              SELECT id FROM tasks WHERE tenant_id = ?
            )`,
    args: [id, tenantId],
  });
}

export async function claimDueReminders(
  at = nowIso(),
  limit = 50,
): Promise<DueReminder[]> {
  const claimAt = normalizeInstant(at, "at");
  const claimLimit = clampClaimLimit(limit);

  if (claimLimit === 0) return [];

  const claimToken = crypto.randomUUID();
  const claimExpiresAt = new Date(
    Date.parse(claimAt) + REMINDER_CLAIM_LEASE_MS,
  ).toISOString();
  const tx = await getDb().transaction("write");

  try {
    const candidates = await tx.execute({
      sql: `SELECT r.id
            FROM reminders r
            JOIN tasks t ON t.id = r.task_id
            JOIN user_profiles u
              ON u.tenant_id = t.tenant_id AND u.telegram_chat_id IS NOT NULL
            WHERE r.sent_at IS NULL
              AND r.remind_at <= ?
              AND t.status = 'open'
              AND (r.claim_expires_at IS NULL OR r.claim_expires_at <= ?)
            ORDER BY r.remind_at ASC, r.id ASC
            LIMIT ?`,
      args: [claimAt, claimAt, claimLimit],
    });
    const candidateIds = candidates.rows.map((row) => String(row.id));

    if (candidateIds.length === 0) {
      await tx.commit();
      return [];
    }

    const placeholders = candidateIds.map(() => "?").join(", ");
    const claimUpdate = await tx.execute({
      sql: `UPDATE reminders
            SET claim_token = ?, claim_expires_at = ?
            WHERE id IN (${placeholders})
              AND sent_at IS NULL
              AND (claim_expires_at IS NULL OR claim_expires_at <= ?)`,
      args: [claimToken, claimExpiresAt, ...candidateIds, claimAt],
    });

    if (claimUpdate.rowsAffected === 0) {
      await tx.commit();
      return [];
    }

    const result = await tx.execute({
      sql: `SELECT r.*, t.title AS task_title, t.status AS task_status,
              u.telegram_chat_id
            FROM reminders r
            JOIN tasks t ON t.id = r.task_id
            JOIN user_profiles u
              ON u.tenant_id = t.tenant_id AND u.telegram_chat_id IS NOT NULL
            WHERE r.id IN (${placeholders})
              AND r.sent_at IS NULL
              AND r.remind_at <= ?
              AND t.status = 'open'
              AND r.claim_token = ?
              AND r.claim_expires_at = ?
            ORDER BY r.remind_at ASC, r.id ASC`,
      args: [
        ...candidateIds,
        claimAt,
        claimToken,
        claimExpiresAt,
      ],
    });

    const claimedReminders = result.rows.map((row) => ({
      ...rowToReminder(row as Record<string, unknown>),
      telegram_chat_id: String(row.telegram_chat_id),
      claim_token: claimToken,
    }));

    await tx.commit();

    return claimedReminders;
  } catch (error) {
    await tx.rollback();
    throw error;
  }
}

export async function markReminderSent(
  id: string,
  claimToken: string,
  at = nowIso(),
): Promise<void> {
  const sentAt = normalizeInstant(at, "at");
  const result = await getDb().execute({
    sql: `UPDATE reminders
          SET sent_at = ?, claim_token = NULL, claim_expires_at = NULL
          WHERE id = ?
            AND sent_at IS NULL
            AND claim_token = ?
            AND claim_expires_at > ?`,
    args: [sentAt, id, claimToken, sentAt],
  });

  if (result.rowsAffected === 0) {
    throw new Error("A reserva do lembrete expirou ou não é mais válida.");
  }
}

export async function getAgenda(
  tenantId: string,
  fromDateKey: string,
  toDateKey: string,
  includeDone = false,
): Promise<{
  from: string;
  to: string;
  start_utc: string;
  end_utc: string;
  days: AgendaDay[];
  count: number;
}> {
  const { start, endExclusive } = localDayRangeUtc(fromDateKey, toDateKey);
  const conditions = [
    "t.tenant_id = ?",
    "t.due_at IS NOT NULL",
    "t.due_at >= ?",
    "t.due_at < ?",
    "t.status != 'cancelled'",
  ];
  const args: string[] = [tenantId, start, endExclusive];

  if (!includeDone) {
    conditions.push("t.status = 'open'");
  }

  const tasksResult = await getDb().execute({
    sql: `SELECT t.*, p.name AS project_name
          FROM tasks t
          LEFT JOIN projects p
            ON p.id = t.project_id AND p.tenant_id = t.tenant_id
          WHERE ${conditions.join(" AND ")}
          ORDER BY t.due_at ASC
          LIMIT 100`,
    args,
  });

  const tasks = tasksResult.rows.map((row) =>
    toTaskView(row as Record<string, unknown>),
  );

  const remindersByTask = new Map<string, AgendaTask["reminders"]>();

  if (tasks.length > 0) {
    const placeholders = tasks.map(() => "?").join(", ");
    const remindersResult = await getDb().execute({
      sql: `SELECT id, task_id, remind_at, sent_at
            FROM reminders
            WHERE task_id IN (${placeholders}) AND sent_at IS NULL
            ORDER BY remind_at ASC`,
      args: tasks.map((task) => task.id),
    });

    for (const row of remindersResult.rows) {
      const taskId = String(row.task_id);
      const list = remindersByTask.get(taskId) ?? [];

      list.push({
        id: String(row.id),
        remind_at: String(row.remind_at),
        remind_local: localLabel(String(row.remind_at)),
        sent_at: row.sent_at === null ? null : String(row.sent_at),
      });
      remindersByTask.set(taskId, list);
    }
  }

  const days = new Map<string, AgendaDay>();

  for (const task of tasks) {
    if (!task.due_at) continue;

    const dateKey = localDateKey(task.due_at);
    const day = days.get(dateKey) ?? {
      date: dateKey,
      label: localDayLabel(dateKey),
      tasks: [],
    };

    day.tasks.push({
      ...task,
      reminders: remindersByTask.get(task.id) ?? [],
    });
    days.set(dateKey, day);
  }

  return {
    from: fromDateKey,
    to: toDateKey,
    start_utc: start,
    end_utc: endExclusive,
    days: [...days.values()],
    count: tasks.length,
  };
}
