CREATE TABLE IF NOT EXISTS telegram_rate_limits (
  tenant_id            TEXT PRIMARY KEY,
  window_started_at_ms INTEGER NOT NULL,
  message_count        INTEGER NOT NULL CHECK (message_count >= 1)
);
