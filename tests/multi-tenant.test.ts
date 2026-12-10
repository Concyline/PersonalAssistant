import assert from "node:assert/strict";
import { after, before, test } from "node:test";
import { mkdtemp, readFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { createClient } from "@libsql/client";
import type { ToolContext } from "eve/tools";

const LEGACY_OWNER_ID = "8637071545";
const LEGACY_UNASSIGNED_ID = "__legacy_unassigned__";
const TENANT_A = "1111111111";
const TENANT_B = "2222222222";
const TOOL_TEST_TENANT_ID = "3333333333";
const ANDROID_TEST_TENANT_ID = "4444444444";

const originalEnvironment = {
  TURSO_DATABASE_URL: process.env.TURSO_DATABASE_URL,
  TURSO_AUTH_TOKEN: process.env.TURSO_AUTH_TOKEN,
  TELEGRAM_LEGACY_OWNER_ID: process.env.TELEGRAM_LEGACY_OWNER_ID,
};

const legacyExpectedRows = {
  projects: [
    {
      id: "legacy-project",
      name: "Projeto legado",
      description: "Descrição preservada",
      status: "paused",
      created_at: "2023-01-02T03:04:05.000Z",
      updated_at: "2023-02-03T04:05:06.000Z",
    },
  ],
  entries: [
    {
      id: "legacy-entry-a",
      kind: "note",
      title: "Nota legada A",
      content: "Conteúdo que deve permanecer intacto.",
      tags: '["legado","preservado"]',
      project_id: "legacy-project",
      status: "active",
      metadata: '{"source":"fixture"}',
      created_at: "2023-03-04T05:06:07.000Z",
      updated_at: "2023-03-05T06:07:08.000Z",
    },
    {
      id: "legacy-entry-b",
      kind: "reference",
      title: "Referência legada",
      content: "Outra linha anterior à migração.",
      tags: "[]",
      project_id: "legacy-project",
      status: "active",
      metadata: null,
      created_at: "2023-04-05T06:07:08.000Z",
      updated_at: "2023-04-06T07:08:09.000Z",
    },
  ],
  entry_links: [
    {
      id: "legacy-entry-link",
      from_entry_id: "legacy-entry-a",
      to_entry_id: "legacy-entry-b",
      relation: "supports",
      created_at: "2023-05-06T07:08:09.000Z",
    },
  ],
  tasks: [
    {
      id: "legacy-task",
      title: "Tarefa legada",
      notes: "Detalhes preservados",
      status: "open",
      priority: "high",
      due_at: "2030-06-07T08:09:10.000Z",
      created_at: "2023-06-07T08:09:10.000Z",
      updated_at: "2023-06-08T09:10:11.000Z",
      completed_at: null,
      project_id: "legacy-project",
      entry_id: "legacy-entry-a",
    },
  ],
  reminders: [
    {
      id: "legacy-reminder",
      task_id: "legacy-task",
      remind_at: "2030-06-06T08:09:10.000Z",
      sent_at: null,
      created_at: "2023-06-09T10:11:12.000Z",
    },
  ],
  telegram_preferences: [
    {
      telegram_user_id: LEGACY_OWNER_ID,
      response_mode: "voice",
      updated_at: "2023-06-10T11:12:13.000Z",
    },
  ],
};

type TestTool = {
  execute(input: Record<string, unknown>, context: ToolContext): unknown;
};

let temporaryDirectory: string | undefined;
let localDb: ReturnType<typeof createClient> | undefined;
let legacyRowsBeforeTenantMigration: typeof legacyExpectedRows;

let tasks: typeof import("../lib/tasks");
let projects: typeof import("../lib/projects");
let entries: typeof import("../lib/entries");
let reminders: typeof import("../lib/reminders");
let userProfiles: typeof import("../lib/user-profiles");
let tenantIdFromContext: typeof import("../agent/tenant").tenantIdFromContext;
let createTaskTool: TestTool;
let listTasksTool: TestTool;
let updateIdentityTool: TestTool;

function database(): ReturnType<typeof createClient> {
  if (!localDb) {
    throw new Error("O banco de teste local ainda não foi inicializado.");
  }

  return localDb;
}

function restoreEnvironmentVariable(
  name: keyof typeof originalEnvironment,
): void {
  const value = originalEnvironment[name];

  if (value === undefined) {
    delete process.env[name];
  } else {
    process.env[name] = value;
  }
}

async function applyMigration(fileName: string): Promise<void> {
  const sql = await readFile(
    new URL(`../db/migrations/${fileName}`, import.meta.url),
    "utf8",
  );
  const transaction = await database().transaction("write");

  try {
    await transaction.executeMultiple(sql);
    await transaction.commit();
  } catch (error) {
    await transaction.rollback();
    throw error;
  }
}

async function insertLegacyRowsBeforeTenantMigration(): Promise<void> {
  const db = database();

  await db.execute({
    sql: `INSERT INTO projects
            (id, name, description, status, created_at, updated_at)
          VALUES (?, ?, ?, ?, ?, ?)`,
    args: [
      "legacy-project",
      "Projeto legado",
      "Descrição preservada",
      "paused",
      "2023-01-02T03:04:05.000Z",
      "2023-02-03T04:05:06.000Z",
    ],
  });

  await db.execute({
    sql: `INSERT INTO entries
            (id, kind, title, content, tags, project_id, status, metadata, created_at, updated_at)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    args: [
      "legacy-entry-a",
      "note",
      "Nota legada A",
      "Conteúdo que deve permanecer intacto.",
      '["legado","preservado"]',
      "legacy-project",
      "active",
      '{"source":"fixture"}',
      "2023-03-04T05:06:07.000Z",
      "2023-03-05T06:07:08.000Z",
    ],
  });

  await db.execute({
    sql: `INSERT INTO entries
            (id, kind, title, content, tags, project_id, status, metadata, created_at, updated_at)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    args: [
      "legacy-entry-b",
      "reference",
      "Referência legada",
      "Outra linha anterior à migração.",
      "[]",
      "legacy-project",
      "active",
      null,
      "2023-04-05T06:07:08.000Z",
      "2023-04-06T07:08:09.000Z",
    ],
  });

  await db.execute({
    sql: `INSERT INTO entry_links
            (id, from_entry_id, to_entry_id, relation, created_at)
          VALUES (?, ?, ?, ?, ?)`,
    args: [
      "legacy-entry-link",
      "legacy-entry-a",
      "legacy-entry-b",
      "supports",
      "2023-05-06T07:08:09.000Z",
    ],
  });

  await db.execute({
    sql: `INSERT INTO tasks
            (id, title, notes, status, priority, due_at, created_at, updated_at,
             completed_at, project_id, entry_id)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    args: [
      "legacy-task",
      "Tarefa legada",
      "Detalhes preservados",
      "open",
      "high",
      "2030-06-07T08:09:10.000Z",
      "2023-06-07T08:09:10.000Z",
      "2023-06-08T09:10:11.000Z",
      null,
      "legacy-project",
      "legacy-entry-a",
    ],
  });

  await db.execute({
    sql: `INSERT INTO reminders (id, task_id, remind_at, sent_at, created_at)
          VALUES (?, ?, ?, ?, ?)`,
    args: [
      "legacy-reminder",
      "legacy-task",
      "2030-06-06T08:09:10.000Z",
      null,
      "2023-06-09T10:11:12.000Z",
    ],
  });

  await db.execute({
    sql: `INSERT INTO telegram_preferences
            (telegram_user_id, response_mode, updated_at)
          VALUES (?, ?, ?)`,
    args: [
      LEGACY_OWNER_ID,
      "voice",
      "2023-06-10T11:12:13.000Z",
    ],
  });
}

async function readRows(
  sql: string,
  columns: readonly string[],
  args: Array<string | number | null> = [],
): Promise<Record<string, unknown>[]> {
  const result = await database().execute({ sql, args });

  return result.rows.map((row) =>
    Object.fromEntries(columns.map((column) => [column, row[column]])),
  );
}

async function readLegacyRows(): Promise<typeof legacyExpectedRows> {
  const [
    projectRows,
    entryRows,
    entryLinkRows,
    taskRows,
    reminderRows,
    preferenceRows,
  ] = await Promise.all([
    readRows(
      "SELECT id, name, description, status, created_at, updated_at FROM projects WHERE id = ?",
      [
        "id",
        "name",
        "description",
        "status",
        "created_at",
        "updated_at",
      ],
      ["legacy-project"],
    ),
    readRows(
      `SELECT id, kind, title, content, tags, project_id, status, metadata,
              created_at, updated_at
       FROM entries WHERE id IN (?, ?) ORDER BY id`,
      [
        "id",
        "kind",
        "title",
        "content",
        "tags",
        "project_id",
        "status",
        "metadata",
        "created_at",
        "updated_at",
      ],
      ["legacy-entry-a", "legacy-entry-b"],
    ),
    readRows(
      `SELECT id, from_entry_id, to_entry_id, relation, created_at
       FROM entry_links WHERE id = ?`,
      ["id", "from_entry_id", "to_entry_id", "relation", "created_at"],
      ["legacy-entry-link"],
    ),
    readRows(
      `SELECT id, title, notes, status, priority, due_at, created_at,
              updated_at, completed_at, project_id, entry_id
       FROM tasks WHERE id = ?`,
      [
        "id",
        "title",
        "notes",
        "status",
        "priority",
        "due_at",
        "created_at",
        "updated_at",
        "completed_at",
        "project_id",
        "entry_id",
      ],
      ["legacy-task"],
    ),
    readRows(
      "SELECT id, task_id, remind_at, sent_at, created_at FROM reminders WHERE id = ?",
      ["id", "task_id", "remind_at", "sent_at", "created_at"],
      ["legacy-reminder"],
    ),
    readRows(
      `SELECT telegram_user_id, response_mode, updated_at
       FROM telegram_preferences WHERE telegram_user_id = ?`,
      ["telegram_user_id", "response_mode", "updated_at"],
      [LEGACY_OWNER_ID],
    ),
  ]);

  return {
    projects: projectRows as typeof legacyExpectedRows.projects,
    entries: entryRows as typeof legacyExpectedRows.entries,
    entry_links: entryLinkRows as typeof legacyExpectedRows.entry_links,
    tasks: taskRows as typeof legacyExpectedRows.tasks,
    reminders: reminderRows as typeof legacyExpectedRows.reminders,
    telegram_preferences:
      preferenceRows as typeof legacyExpectedRows.telegram_preferences,
  };
}

function telegramToolContext(tenantId: string): ToolContext {
  const auth = {
    attributes: { tenant_id: tenantId },
    authenticator: "telegram-webhook",
    issuer: "telegram",
    principalId: `telegram:${tenantId}`,
    principalType: "user",
  };

  return {
    session: {
      auth: { current: auth, initiator: auth },
    },
  } as unknown as ToolContext;
}

function androidToolContext(
  tenantId: string,
  principalId: string = tenantId,
): ToolContext {
  const auth = {
    attributes: { profile_ready: "true", tenant_id: tenantId },
    authenticator: "android",
    issuer: "android",
    principalId,
    principalType: "user",
  };

  return {
    session: {
      auth: { current: auth, initiator: auth },
    },
  } as unknown as ToolContext;
}

before(async () => {
  temporaryDirectory = await mkdtemp(
    path.join(tmpdir(), "personal-assistant-multi-tenant-"),
  );
  const databasePath = path.join(temporaryDirectory, "tests.db");
  const databaseUrl = pathToFileURL(databasePath).href;

  if (!databaseUrl.startsWith("file:")) {
    throw new Error("Os testes só podem usar um banco libSQL local.");
  }

  process.env.TURSO_DATABASE_URL = databaseUrl;
  process.env.TELEGRAM_LEGACY_OWNER_ID = LEGACY_OWNER_ID;
  delete process.env.TURSO_AUTH_TOKEN;

  const { getDb } = await import("../lib/db");
  localDb = getDb();

  await applyMigration("0001_init.sql");
  await applyMigration("0002_knowledge.sql");
  await applyMigration("0003_telegram_preferences.sql");
  await insertLegacyRowsBeforeTenantMigration();
  legacyRowsBeforeTenantMigration = await readLegacyRows();

  await applyMigration("0004_multi_tenant.sql");

  [
    tasks,
    projects,
    entries,
    reminders,
    userProfiles,
    { tenantIdFromContext },
    { default: createTaskTool },
    { default: listTasksTool },
    { default: updateIdentityTool },
  ] = await Promise.all([
    import("../lib/tasks"),
    import("../lib/projects"),
    import("../lib/entries"),
    import("../lib/reminders"),
    import("../lib/user-profiles"),
    import("../agent/tenant"),
    import("../agent/tools/create_task"),
    import("../agent/tools/list_tasks"),
    import("../agent/tools/update_identity"),
  ]);

  createTaskTool = createTaskTool as unknown as TestTool;
  listTasksTool = listTasksTool as unknown as TestTool;
  updateIdentityTool = updateIdentityTool as unknown as TestTool;
});

after(async () => {
  await localDb?.close();

  if (temporaryDirectory) {
    await rm(temporaryDirectory, {
      recursive: true,
      force: true,
      maxRetries: 5,
      retryDelay: 100,
    });
  }

  restoreEnvironmentVariable("TURSO_DATABASE_URL");
  restoreEnvironmentVariable("TURSO_AUTH_TOKEN");
  restoreEnvironmentVariable("TELEGRAM_LEGACY_OWNER_ID");
});

test("migra dados legados intactos e atribui tarefas, projetos e entradas ao proprietário", async () => {
  assert.deepEqual(legacyRowsBeforeTenantMigration, legacyExpectedRows);
  assert.deepEqual(await readLegacyRows(), legacyRowsBeforeTenantMigration);

  for (const table of ["tasks", "projects", "entries"] as const) {
    const result = await database().execute({
      sql: `SELECT tenant_id FROM ${table} WHERE id LIKE 'legacy-%'`,
    });

    assert.ok(result.rows.length > 0);
    assert.ok(
      result.rows.every((row) => row.tenant_id === LEGACY_UNASSIGNED_ID),
      `${table} deve receber o tenant legado antes do cadastro do proprietário`,
    );
  }

  const profile = await userProfiles.ensureTelegramUserProfile(
    LEGACY_OWNER_ID,
    LEGACY_OWNER_ID,
  );

  assert.deepEqual(profile, {
    tenant_id: LEGACY_OWNER_ID,
    preferred_name: null,
    telegram_chat_id: LEGACY_OWNER_ID,
  });
  assert.deepEqual(await readLegacyRows(), legacyRowsBeforeTenantMigration);

  for (const table of ["tasks", "projects", "entries"] as const) {
    const result = await database().execute({
      sql: `SELECT tenant_id FROM ${table} WHERE id LIKE 'legacy-%'`,
    });

    assert.ok(result.rows.every((row) => row.tenant_id === LEGACY_OWNER_ID));
  }
});

test("isola tarefas, projetos, entradas e lembretes entre tenants", async () => {
  const projectA = await projects.createProject(TENANT_A, {
    name: "Projeto privado A",
  });
  const projectB = await projects.createProject(TENANT_B, {
    name: "Projeto privado B",
  });
  const taskA = await tasks.createTask(TENANT_A, {
    title: "Tarefa privada A",
    project_id: projectA.id,
  });
  const taskB = await tasks.createTask(TENANT_B, {
    title: "Tarefa privada B",
    project_id: projectB.id,
  });
  const entryA = await entries.createEntry(TENANT_A, {
    kind: "note",
    title: "Entrada privada A",
    content: "Conteúdo A",
    project_id: projectA.id,
  });
  const entryB = await entries.createEntry(TENANT_B, {
    kind: "note",
    title: "Entrada privada B",
    content: "Conteúdo B",
    project_id: projectB.id,
  });
  const reminderA = await reminders.setReminder(
    TENANT_A,
    taskA.id,
    new Date(Date.now() + 10 * 24 * 60 * 60 * 1000).toISOString(),
  );
  const reminderB = await reminders.setReminder(
    TENANT_B,
    taskB.id,
    new Date(Date.now() + 11 * 24 * 60 * 60 * 1000).toISOString(),
  );

  assert.equal(await tasks.getTask(TENANT_B, taskA.id), null);
  assert.deepEqual(
    (await tasks.listTasks(TENANT_B, { status: "all" })).map(({ id }) => id),
    [taskB.id],
  );
  await assert.rejects(
    tasks.updateTask(TENANT_B, taskA.id, { title: "Alteração indevida" }),
    /Tarefa não encontrada/,
  );
  await assert.rejects(
    tasks.completeTask(TENANT_B, taskA.id),
    /Tarefa não encontrada/,
  );
  await assert.rejects(
    tasks.deleteTask(TENANT_B, taskA.id, "delete"),
    /Tarefa não encontrada/,
  );
  assert.equal((await tasks.getTask(TENANT_A, taskA.id))?.title, taskA.title);

  assert.equal(await projects.getProject(TENANT_B, projectA.id), null);
  assert.deepEqual(
    (await projects.listProjects(TENANT_B)).map(({ id }) => id),
    [projectB.id],
  );
  await assert.rejects(
    projects.updateProject(TENANT_B, projectA.id, {
      name: "Alteração indevida",
    }),
    /Projeto não encontrado/,
  );
  await assert.rejects(
    projects.deleteProject(TENANT_B, projectA.id),
    /Projeto não encontrado/,
  );
  assert.equal(
    (await projects.getProject(TENANT_A, projectA.id))?.name,
    projectA.name,
  );

  assert.equal(await entries.getEntry(TENANT_B, entryA.id), null);
  assert.deepEqual(
    (await entries.searchEntries(TENANT_B)).map(({ id }) => id),
    [entryB.id],
  );
  await assert.rejects(
    entries.updateEntry(TENANT_B, entryA.id, { title: "Alteração indevida" }),
    /Entrada não encontrada/,
  );
  await assert.rejects(
    entries.deleteEntry(TENANT_B, entryA.id),
    /Entrada não encontrada/,
  );
  assert.equal((await entries.getEntry(TENANT_A, entryA.id))?.title, entryA.title);

  assert.deepEqual(
    (await reminders.listReminders(TENANT_B, { pending_only: false })).map(
      ({ id }) => id,
    ),
    [reminderB.id],
  );
  await assert.rejects(
    reminders.cancelReminder(TENANT_B, reminderA.id),
    /Lembrete não encontrado/,
  );
  await assert.rejects(
    reminders.setReminder(
      TENANT_B,
      taskA.id,
      new Date(Date.now() + 12 * 24 * 60 * 60 * 1000).toISOString(),
    ),
    /Tarefa não encontrada/,
  );
  assert.deepEqual(
    (await reminders.listReminders(TENANT_A, { pending_only: false })).map(
      ({ id }) => id,
    ),
    [reminderA.id],
  );
});

test("bloqueia ferramentas de dados sem nome preferido e permite concluir o cadastro", async () => {
  const context = telegramToolContext(TOOL_TEST_TENANT_ID);
  const profile = await userProfiles.ensureTelegramUserProfile(
    TOOL_TEST_TENANT_ID,
    TOOL_TEST_TENANT_ID,
  );

  assert.equal(profile.preferred_name, null);
  await assert.rejects(
    tenantIdFromContext(context),
    /cadastro ainda não tem nome preferido/,
  );
  await assert.rejects(
    createTaskTool.execute({ title: "Não deve ser criada" }, context),
    /cadastro ainda não tem nome preferido/,
  );
  await assert.rejects(
    listTasksTool.execute({}, context),
    /cadastro ainda não tem nome preferido/,
  );
  assert.deepEqual(
    await tasks.listTasks(TOOL_TEST_TENANT_ID, { status: "all" }),
    [],
  );

  assert.deepEqual(
    await updateIdentityTool.execute({ preferred_name: "Áureo" }, context),
    { preferred_name: "Áureo", updated: true },
  );
  assert.equal(await tenantIdFromContext(context), TOOL_TEST_TENANT_ID);

  const created = (await createTaskTool.execute(
    { title: "Tarefa após cadastro" },
    context,
  )) as { title: string };
  assert.equal(created.title, "Tarefa após cadastro");

  const listed = (await listTasksTool.execute({}, context)) as {
    count: number;
    tasks: Array<{ title: string }>;
  };
  assert.equal(listed.count, 1);
  assert.equal(listed.tasks[0]?.title, "Tarefa após cadastro");
});

test("canal Android usa o mesmo tenant do Telegram nos dois sentidos", async () => {
  const androidContext = androidToolContext(ANDROID_TEST_TENANT_ID);
  const telegramContext = telegramToolContext(ANDROID_TEST_TENANT_ID);

  // O cadastro já existe pelo Telegram; falta só o nome preferido.
  await userProfiles.ensureTelegramUserProfile(
    ANDROID_TEST_TENANT_ID,
    ANDROID_TEST_TENANT_ID,
  );

  await assert.rejects(
    tenantIdFromContext(androidContext),
    /cadastro ainda não tem nome preferido/,
  );
  await assert.rejects(
    tenantIdFromContext(
      androidToolContext(ANDROID_TEST_TENANT_ID, "identidade-divergente"),
    ),
    /identidade do usuário do Android não é válida/,
  );

  assert.deepEqual(
    await updateIdentityTool.execute(
      { preferred_name: "Áureo" },
      androidContext,
    ),
    { preferred_name: "Áureo", updated: true },
  );
  assert.equal(
    await tenantIdFromContext(androidContext),
    ANDROID_TEST_TENANT_ID,
  );

  await createTaskTool.execute({ title: "Tarefa do app Android" }, androidContext);
  await createTaskTool.execute({ title: "Tarefa do Telegram" }, telegramContext);

  const listedOnAndroid = (await listTasksTool.execute({}, androidContext)) as {
    tasks: Array<{ title: string }>;
  };
  const listedOnTelegram = (await listTasksTool.execute({}, telegramContext)) as {
    tasks: Array<{ title: string }>;
  };
  const titles = (listed: { tasks: Array<{ title: string }> }) =>
    listed.tasks.map(({ title }) => title).sort();

  assert.deepEqual(titles(listedOnAndroid), [
    "Tarefa do Telegram",
    "Tarefa do app Android",
  ]);
  assert.deepEqual(titles(listedOnTelegram), titles(listedOnAndroid));
});
