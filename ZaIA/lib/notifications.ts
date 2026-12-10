import { nowIso } from "./time";
import {
  claimDueReminders,
  markReminderSent,
  type Reminder,
} from "./reminders";
import { sendTelegramText } from "./telegram";

export interface ReminderDispatchResult {
  checked: number;
  sent: number;
  failed: number;
}

function reminderMessage(reminder: Reminder): string {
  return `⏰ Lembrete: ${reminder.task_title}\nHorário: ${reminder.remind_local}`;
}

export async function sendDueReminders(): Promise<ReminderDispatchResult> {
  const reminders = await claimDueReminders(nowIso(), 20);
  let sent = 0;
  let failed = 0;

  for (const reminder of reminders) {
    try {
      await sendTelegramText(
        reminder.telegram_chat_id,
        reminderMessage(reminder),
      );
      // O Bot API não oferece chave de idempotência: uma queda após a entrega e
      // antes desta gravação pode permitir novo envio após expirar a reserva.
      await markReminderSent(reminder.id, reminder.claim_token);
      sent += 1;
    } catch (error) {
      failed += 1;
      console.error(
        `Falha ao enviar lembrete ${reminder.id}:`,
        error instanceof Error ? error.message : error,
      );
    }
  }

  if (reminders.length > 0) {
    console.log(
      `Lembretes: ${reminders.length} vencidos, ${sent} enviados, ${failed} falharam.`,
    );
  }

  return { checked: reminders.length, sent, failed };
}
