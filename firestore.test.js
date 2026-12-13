const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_verdant_123";
const BOB_UID = "bob_verdant_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    email: "aarav@verdant.app",
    phone: "+91 98765 43210",
    photoUrl: "https://example.com/avatar.png",
    avatarIcon: "sprout",
    sunlightXp: 145,
    weeklyXp: 145,
    monthlyXp: 420,
    waterDrops: 8,
    gardenCoins: 30,
    streakFreezes: 2,
    currentStreak: 5,
    longestStreak: 14,
    dailyStudyGoalMinutes: 180,
    totalStudyMinutes: 360,
    lastCheckInDate: "",
    checkInCycleDay: 0,
    lastActiveDate: "2026-12-13",
    selectedSound: "MARIMBA",
    soundEnabled: true,
    habitRemindersEnabled: true,
    taskRemindersEnabled: true,
    calendarAlertsEnabled: true,
    pomodoroChimeEnabled: true,
    reflectionRemindersEnabled: true,
    goalDeadlinesEnabled: true,
    weeklyReportsEnabled: true,
    quietHoursEnabled: false,
    quietHoursStart: "22:00",
    quietHoursEnd: "07:00",
    darkModeEnabled: false,
    accentTheme: "EMERALD",
    fontScaleMode: "DEFAULT",
    compactLayout: false,
    languageCode: "en",
    reducedMotion: false,
    hapticsEnabled: true,
    leaderboardPublic: true,
    unlockedSpecies: ["MANGO"],
    unlockedDecorations: ["STONE_PATH"],
    placedDecorations: ["STONE_PATH"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTask(ts) {
  return {
    title: "Solve 20 Polity MCQs",
    timeBlock: "MORNING",
    dueTime: "10:30 AM",
    dateKey: "2026-12-13",
    priority: "HIGH",
    completed: false,
    reminderEnabled: true,
    xpAwarded: false,
    goalId: "goal_1",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validGoal(ts) {
  return {
    title: "Master Kotlin Coroutines",
    description: "Build production async flows",
    category: "PROGRAMMING",
    priority: "HIGH",
    startDate: "2026-12-01",
    targetDate: "2027-01-31",
    archived: false,
    completed: false,
    rewarded: false,
    milestones: [{ id: "m1", title: "Finish Flow basics", targetDate: "2026-12-20", completed: false }],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSkill(ts) {
  return {
    name: "Jetpack Compose",
    category: "Programming",
    currentLevel: "INTERMEDIATE",
    targetLevel: "ADVANCED",
    learningMinutes: 180,
    practiceCount: 6,
    resources: ["Android Compose Pathway"],
    milestones: [{ id: "sm1", title: "Build custom Canvas", completed: true }],
    projects: ["Verdant Garden Canvas"],
    notes: "Focus on state hoisting and stability",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validJournal(dateKey, ts) {
  return {
    dateKey,
    reflection: "Great focus today.",
    learnedToday: "Firestore security rules testing",
    wentWell: "Morning deep work block",
    couldImprove: "Start evening wind-down earlier",
    tomorrowPriority: "Complete architecture review",
    mood: "CALM",
    tags: ["focus", "growth"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validNote(ts) {
  return {
    title: "Compose Performance Checklist",
    content: "Use remember, derivedStateOf, stable keys, and avoid heavy allocations in draw.",
    category: "PROGRAMMING",
    tags: ["android", "compose"],
    pinned: true,
    favorite: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoutine(ts) {
  return {
    name: "Morning Botanical Start",
    slot: "MORNING",
    startMinutes: 390,
    endMinutes: 450,
    repeatDays: [1, 2, 3, 4, 5, 6, 7],
    steps: ["Hydrate", "10m Stretch", "Plan top 3 tasks"],
    reminderEnabled: true,
    paused: false,
    completedDates: ["2026-12-12"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAchievement(id, ts) {
  return {
    achievementId: id,
    title: "First Task Completed",
    category: "TASKS",
    xpAwarded: 25,
    coinsAwarded: 10,
    claimed: true,
    unlockedAt: ts,
  };
}

function validLeaderboard(uid, ts, publicVisible = true) {
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    photoUrl: "https://example.com/avatar.png",
    avatarIcon: "sprout",
    gardenLevel: 4,
    badge: "Sprout Keeper",
    weeklyXp: 420,
    monthlyXp: 1200,
    allTimeXp: 2400,
    studyMinutes: 600,
    habitConsistency: 85,
    longestStreak: 14,
    publicVisible,
    createdAt: ts,
    updatedAt: ts,
  };
}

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("journalEntries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
});

test("User profile: owner CRUD succeeds with personalization fields, PII isolated, ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      languageCode: "hi",
      accentTheme: "SKY",
      reducedMotion: true,
      leaderboardPublic: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user PII read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hijack" }));

  // Ghost field rejected
  await assertFails(bobDb.collection("users").doc(BOB_UID).set({ ...validProfile(BOB_UID, ts), isAdmin: true }));
});

test("Goals, Skills, Journal, Notes, Routines, Achievements: owner CRUD & strict privacy isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const ts2 = new Date(Date.now() - 1000);

  // Task with goalId
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set(validTask(ts)));

  // Goals
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_1").set(validGoal(ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_1").update({
      archived: true,
      updatedAt: ts2,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("goals").get());

  // Skills
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").set(validSkill(ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").update({
      learningMinutes: 240,
      practiceCount: 7,
      updatedAt: ts2,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("skills").doc("skill_1").get());

  // Private Journal (strictly owner-only)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journalEntries").doc("2026-12-13").set(validJournal("2026-12-13", ts))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journalEntries").doc("2026-12-13").update({
      reflection: "Updated reflection",
      updatedAt: ts2,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("journalEntries").doc("2026-12-13").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("journalEntries").get());

  // Private Notes Vault
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set(validNote(ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      favorite: true,
      updatedAt: ts2,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Routines
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("routines").doc("r_1").set(validRoutine(ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("routines").doc("r_1").update({
      paused: true,
      updatedAt: ts2,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("routines").get());

  // Achievements (immutable once claimed)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("first_task").set(validAchievement("first_task", ts))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("first_task").update({
      xpAwarded: 999,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("achievements").get());
});

test("Leaderboard: privacy toggle hides profile from others while owner retains access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboard(ALICE_UID, ts, true)));
  await assertSucceeds(bobDb.collection("leaderboard").doc(BOB_UID).set(validLeaderboard(BOB_UID, ts, true)));

  // Public filtered list succeeds
  await assertSucceeds(bobDb.collection("leaderboard").where("publicVisible", "==", true).limit(50).get());

  // Unfiltered list denied
  await assertFails(bobDb.collection("leaderboard").get());

  // Alice hides her profile
  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      publicVisible: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can still read her own hidden doc, Bob cannot!
  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("leaderboard").doc(ALICE_UID).get());

  // Cross-user write denied
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      weeklyXp: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verdant 2.0: Immutable XP/Coins ledger and Daily Missions enforce idempotency and owner-only isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Immutable ledger creation succeeds for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger").doc("tx_day_1_xp").set({
      txId: "tx_day_1_xp",
      currency: "XP",
      delta: 25,
      source: "ACTIVE_DAY_REWARD",
      description: "Active Day 1 milestone",
      provisional: false,
      createdAt: ts,
    })
  );

  // Ledger entries are strictly immutable (update denied even for owner)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledger").doc("tx_day_1_xp").update({
      delta: 9999,
    })
  );

  // Cross-user read/write denied on ledger
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ledger").get());

  // Daily missions claim record
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("missions").doc("2026-12-13").set({
      dateKey: "2026-12-13",
      claimedMissionIds: ["m_finish_1_task"],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("missions").doc("2026-12-13").get());
});

test("Verdant 2.0: 10-Digit Public UID Directory blocks enumeration, rejects collisions/PII, and enforces privacy toggle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 5000);
  const aliceUid10 = "4829105736";

  const validPublicDoc = {
    publicUid: aliceUid10,
    userId: ALICE_UID,
    displayName: "Aarav Pro",
    photoUrl: "https://example.com/a.png",
    avatarIcon: "sprout",
    gardenLevel: 12,
    badge: "Master Botanist",
    allTimeXp: 1850,
    weeklyXp: 420,
    studyMinutes: 640,
    habitConsistency: 88,
    longestStreak: 19,
    activeDayCount: 42,
    totalCompletedActivities: 118,
    achievementsCount: 6,
    publicVisible: true,
    createdAt: ts,
    updatedAt: ts,
  };

  // Unauthenticated lookup denied
  await assertFails(unauthDb.collection("uidDirectory").doc(aliceUid10).get());

  // Invalid UID format (<10 digits or non-numeric) denied
  await assertFails(aliceDb.collection("uidDirectory").doc("12345").set({ ...validPublicDoc, publicUid: "12345" }));

  // PII field rejected in uidDirectory
  await assertFails(aliceDb.collection("uidDirectory").doc(aliceUid10).set({ ...validPublicDoc, email: "leak@test.com" }));

  // Valid create succeeds
  await assertSucceeds(aliceDb.collection("uidDirectory").doc(aliceUid10).set(validPublicDoc));

  // Exact-match lookup by another signed-in user succeeds while public
  await assertSucceeds(bobDb.collection("uidDirectory").doc(aliceUid10).get());

  // Listing / scraping uidDirectory is strictly denied!
  await assertFails(bobDb.collection("uidDirectory").limit(10).get());

  // Collision hijack by Bob denied
  await assertFails(
    bobDb.collection("uidDirectory").doc(aliceUid10).set({
      ...validPublicDoc,
      userId: BOB_UID,
      displayName: "Bob Hijack",
    })
  );

  // Alice hides profile -> Bob can no longer look her up by UID, Alice still can
  await assertSucceeds(
    aliceDb.collection("uidDirectory").doc(aliceUid10).update({
      publicVisible: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("uidDirectory").doc(aliceUid10).get());
  await assertSucceeds(aliceDb.collection("uidDirectory").doc(aliceUid10).get());
});

