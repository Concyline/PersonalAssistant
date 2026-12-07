import { randomUUID } from "node:crypto";

import { getDb } from "./db";
import { nowIso } from "./time";

export async function ensureTaskReminder(
  taskId: string,
  remindAt: string,
): Promise<void> {
  const db = getDb();
  const existing = await db.execute({
    sql: `SELECT id FROM reminders
          WHERE task_id = ? AND remind_at = ? AND sent_at IS NULL
          LIMIT 1`,
    args: [taskId, remindAt],
  });

  if (existing.rows.length > 0) return;

  await db.execute({
    sql: `INSERT INTO reminders (id, task_id, remind_at, sent_at, created_at)
          VALUES (?, ?, ?, NULL, ?)`,
    args: [randomUUID(), taskId, remindAt, nowIso()],
  });
}

export async function removePendingTaskReminder(
  taskId: string,
  remindAt: string,
): Promise<void> {
  await getDb().execute({
    sql: `DELETE FROM reminders
          WHERE task_id = ? AND remind_at = ? AND sent_at IS NULL`,
    args: [taskId, remindAt],
  });
}
