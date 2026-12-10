CREATE TABLE IF NOT EXISTS telegram_preferences (
  telegram_user_id TEXT PRIMARY KEY,
  response_mode    TEXT NOT NULL DEFAULT 'text'
                   CHECK (response_mode IN ('text', 'voice')),
  updated_at       TEXT NOT NULL
);
