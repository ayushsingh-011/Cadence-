const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_cadence_01";
const BOB_UID = "bob_cadence_02";
const TODAY = "2026-12-26";
const MONTH = "2026-12";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("leaderboards").doc(MONTH).collection("entries").where("listed", "==", true).get()
  );
});

test("User profile create, partial update, theme toggle, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alex Rivera",
      role: "Developer",
      primaryGoal: "Ship production AI systems",
      themePref: "OBSIDIAN",
      onboarded: true,
      dailyXp: 0,
      dailyXpDate: TODAY,
      totalMonthlyXp: 0,
      monthlyXpMonth: MONTH,
      currentStreak: 0,
      lastActiveDate: "",
      customTracks: ["Deep Work", "Skill Learning", "Projects", "Health", "Personal"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Theme update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themePref: "OLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read or mutate Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ themePref: "OBSIDIAN", updatedAt: now })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themePref: "OBSIDIAN",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Tasks CRUD, completion toggle, and @DocumentId absence guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      title: "Architect vector indexing",
      description: "Design HNSW benchmark suite",
      track: "Deep Work",
      blockType: "DEEP_WORK",
      energyLevel: "HIGH",
      scheduledDate: TODAY,
      startTime: "09:00",
      durationMinutes: 90,
      priority: 1,
      completed: false,
      xpAwarded: 0,
      sortOrder: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List own subcollection succeeds (empty or populated)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").where("scheduledDate", "==", TODAY).get()
  );

  // Complete task
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      xpAwarded: 35,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject id field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_bad").set({
      id: "task_bad",
      title: "Invalid",
      track: "Deep Work",
      blockType: "ADMIN",
      energyLevel: "LOW",
      scheduledDate: TODAY,
      durationMinutes: 20,
      priority: 2,
      completed: false,
      xpAwarded: 0,
      sortOrder: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject excessive XP (>50)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      xpAwarded: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get());
});

test("Daily routine, clarity roadmap, weekly report, and activity log", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_routines").doc(TODAY).set({
      dateKey: TODAY,
      rawBrainDump: "Finish API spec, review PRs, run 5k",
      agentStrategy: "Front-load deep architecture work during peak focus.",
      nextActionTitle: "Draft API spec outline",
      nextActionReason: "Highest leverage unblock before team review.",
      burnoutRisk: "LOW",
      totalPlannedMinutes: 240,
      recoveryMinutes: 45,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("roadmaps").doc("rm_1").set({
      vagueGoal: "Learn AI",
      title: "Applied LLM Engineering Path",
      subDomain: "Production RAG & Agents",
      currentLevel: "Intermediate Python",
      dailyHours: 1.5,
      endObjective: "Deploy a grounded agent with evals",
      finishLineSummary: "Live API with 90% eval pass rate",
      milestones: [
        {
          title: "Embeddings & Retrieval",
          finishLine: "Benchmark 3 chunking strategies",
          durationDays: 7,
          resources: ["Vector search guide"],
          microTasks: ["Implement cosine similarity baseline"],
          completed: false,
        },
      ],
      injectedToDaily: false,
      progressPercent: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("weekly_reports").doc("2026-W52").set({
      weekKey: "2026-W52",
      completionRate: 82,
      deepWorkHours: 14.5,
      momentumScore: 86,
      burnoutScore: 22,
      completedCount: 18,
      totalCount: 22,
      executiveSummary: "Strong execution rhythm with balanced recovery.",
      nextWeekRecommendations: ["Protect 90m morning sprint", "Batch admin after 3 PM"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc(TODAY).set({
      dateKey: TODAY,
      completedTasks: 4,
      deepWorkMinutes: 150,
      recoveryMinutes: 30,
      xpEarned: 135,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Activity log daily XP cap (<=300)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc(TODAY).update({
      xpEarned: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Monthly leaderboard: public query, own write, anti-cheat XP delta cap", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Initial create within daily XP cap
  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(MONTH).collection("entries").doc(ALICE_UID).set({
      userId: ALICE_UID,
      monthKey: MONTH,
      displayName: "Alex Rivera",
      role: "Developer",
      xp: 120,
      streak: 4,
      completedTasks: 6,
      listed: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can read listed entries via filtered query
  await assertSucceeds(
    bobDb.collection("leaderboards").doc(MONTH).collection("entries").where("listed", "==", true).get()
  );

  // Unfiltered leaderboard query fails (must include listed == true)
  await assertFails(
    bobDb.collection("leaderboards").doc(MONTH).collection("entries").get()
  );

  // Bob cannot spoof Alice's entry
  await assertFails(
    bobDb.collection("leaderboards").doc(MONTH).collection("entries").doc(ALICE_UID).update({
      xp: 150,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can increment within delta cap (<=300)
  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(MONTH).collection("entries").doc(ALICE_UID).update({
      xp: 260,
      completedTasks: 10,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Anti-cheat rejects sudden +1000 XP jump
  await assertFails(
    aliceDb.collection("leaderboards").doc(MONTH).collection("entries").doc(ALICE_UID).update({
      xp: 1260,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject PII field (email) on leaderboard entry
  await assertFails(
    bobDb.collection("leaderboards").doc(MONTH).collection("entries").doc(BOB_UID).set({
      userId: BOB_UID,
      monthKey: MONTH,
      displayName: "Bob",
      email: "bob@example.com",
      role: "Founder",
      xp: 50,
      streak: 1,
      completedTasks: 2,
      listed: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
