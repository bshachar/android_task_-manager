const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write projects or tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/tasks`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/tasks`).doc("task_1").set({
      userId: ALICE_UID,
      projectId: "inbox",
      title: "Unauthorized",
      notes: "",
      completed: false,
      priority: "MEDIUM",
      recurrence: "NONE",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated owner: valid project create, update, and list succeed; invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid project create (matches Kotlin ProjectRepository)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_work").set({
      userId: ALICE_UID,
      name: "Work Sprint",
      colorKey: "cobalt",
      iconKey: "work",
      sortOrder: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own projects
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).get());

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_work").update({
      name: "Work Q4 Sprint",
      colorKey: "emerald",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject reserved 'inbox' project document ID
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("inbox").set({
      userId: ALICE_UID,
      name: "Inbox",
      colorKey: "cobalt",
      iconKey: "folder",
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost field (Shadow Update Test)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_ghost").set({
      userId: ALICE_UID,
      name: "Ghost",
      colorKey: "cobalt",
      iconKey: "folder",
      sortOrder: 0,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_work").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: tasks with inbox and existing project succeed; orphaned projectId fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create a parent project
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_home").set({
      userId: ALICE_UID,
      name: "Home",
      colorKey: "amber",
      iconKey: "home",
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create task in inbox without optional fields
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_inbox").set({
      userId: ALICE_UID,
      projectId: "inbox",
      title: "Call dentist",
      notes: "Ask about morning slot",
      completed: false,
      priority: "HIGH",
      recurrence: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create recurring task in proj_home with due date and reminder
  const due = Date.now() + 86400000;
  const reminder = Date.now() + 82800000;
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_home").set({
      userId: ALICE_UID,
      projectId: "proj_home",
      title: "Water plants",
      notes: "",
      completed: false,
      priority: "MEDIUM",
      recurrence: "WEEKLY",
      dueAtEpochMillis: due,
      reminderAtEpochMillis: reminder,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Toggle completion (Action 1)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_home").update({
      completed: true,
      completedAtEpochMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Edit task and move back to inbox (Action 2)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_home").update({
      projectId: "inbox",
      title: "Water indoor plants",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Orphaned projectId must be rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_orphan").set({
      userId: ALICE_UID,
      projectId: "proj_does_not_exist",
      title: "Orphan task",
      notes: "",
      completed: false,
      priority: "LOW",
      recurrence: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Including @DocumentId `id` field in payload must be rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_with_id").set({
      id: "task_with_id",
      userId: ALICE_UID,
      projectId: "inbox",
      title: "Bad id field",
      notes: "",
      completed: false,
      priority: "LOW",
      recurrence: "NONE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future tampered timestamp must be rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/tasks`).doc("task_future_ts").set({
      userId: ALICE_UID,
      projectId: "inbox",
      title: "Future timestamp",
      notes: "",
      completed: false,
      priority: "LOW",
      recurrence: "NONE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const created = new Date(Date.now() - 10000);
    await db.collection(`users/${BOB_UID}/projects`).doc("bob_proj").set({
      userId: BOB_UID,
      name: "Bob Secret",
      colorKey: "coral",
      iconKey: "work",
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection(`users/${BOB_UID}/tasks`).doc("bob_task").set({
      userId: BOB_UID,
      projectId: "bob_proj",
      title: "Bob Private Task",
      notes: "",
      completed: false,
      priority: "HIGH",
      recurrence: "NONE",
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/tasks`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/tasks`).doc("bob_task").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/tasks`).doc("bob_task").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/tasks`).doc("bob_task").delete());
});
