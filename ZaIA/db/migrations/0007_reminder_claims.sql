ALTER TABLE reminders
  ADD COLUMN claim_token TEXT;

ALTER TABLE reminders
  ADD COLUMN claim_expires_at TEXT;

CREATE INDEX IF NOT EXISTS idx_reminders_pending_claim_expires
  ON reminders (claim_expires_at, remind_at)
  WHERE sent_at IS NULL;
