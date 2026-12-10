CREATE TABLE IF NOT EXISTS user_profiles (
  tenant_id        TEXT PRIMARY KEY,
  preferred_name   TEXT,
  telegram_chat_id TEXT UNIQUE,
  created_at       TEXT NOT NULL,
  updated_at       TEXT NOT NULL
);

ALTER TABLE tasks
  ADD COLUMN tenant_id TEXT NOT NULL DEFAULT '__legacy_unassigned__';

ALTER TABLE projects
  ADD COLUMN tenant_id TEXT NOT NULL DEFAULT '__legacy_unassigned__';

ALTER TABLE entries
  ADD COLUMN tenant_id TEXT NOT NULL DEFAULT '__legacy_unassigned__';

CREATE INDEX IF NOT EXISTS idx_tasks_tenant_status_due
  ON tasks (tenant_id, status, due_at);

CREATE INDEX IF NOT EXISTS idx_projects_tenant_status
  ON projects (tenant_id, status, updated_at);

CREATE INDEX IF NOT EXISTS idx_entries_tenant_kind_created
  ON entries (tenant_id, kind, created_at);

CREATE INDEX IF NOT EXISTS idx_entries_tenant_status
  ON entries (tenant_id, status, updated_at);
