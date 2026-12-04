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

function validProjectPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Deep Space Mystery",
    scriptText: "What lies beyond the event horizon of a supermassive black hole?",
    category: "Space Exploration",
    language: "English",
    detectedLanguage: "English",
    voiceId: "exploring_narrator",
    voiceGender: "Male",
    reactionMode: "Auto (Smart AI)",
    exploringMode: true,
    speakingSpeed: 1.0,
    voicePitch: 1.0,
    emotionIntensity: 0.75,
    expressiveness: 0.8,
    voiceStyle: "Documentary",
    pauseStyle: "Natural Breathing",
    pronunciationStyle: "Crisp Articulation",
    accent: "Neutral International",
    scenes: [
      {
        sceneIndex: 0,
        sceneTitle: "The Horizon",
        text: "What lies beyond the event horizon of a supermassive black hole?",
        reaction: "Exploring Reaction",
        voiceDirection: "Curious, deep, measured pace",
        annotatedText: "What lies... beyond the event horizon of a supermassive black hole?",
        emphasisKeywords: ["event horizon", "supermassive"],
        durationSeconds: 4.5,
      },
    ],
    totalDurationSeconds: 4.5,
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated user cannot list, read, or write projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Owner can create, list, get, partially update, and delete valid project", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");

  await assertSucceeds(projectRef.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertSucceeds(projectRef.get());

  await assertSucceeds(
    projectRef.update({
      title: "Updated Space Mystery",
      speakingSpeed: 1.15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(projectRef.delete());
});

test("Cross-user access is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("bob_proj")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").get());
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("bob_proj")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Rejects ghost fields, @DocumentId id field, immutable createdAt change, and out-of-bounds values", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Extra @DocumentId 'id' field must fail
  await assertFails(col.doc("proj_bad_id").set(validProjectPayload(ALICE_UID, { id: "proj_bad_id" })));

  // Ghost field must fail
  await assertFails(col.doc("proj_ghost").set(validProjectPayload(ALICE_UID, { isAdmin: true })));

  // Future timestamp must fail
  await assertFails(
    col.doc("proj_future").set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Out of bounds speed must fail
  await assertFails(col.doc("proj_speed").set(validProjectPayload(ALICE_UID, { speakingSpeed: 3.5 })));

  // Valid create followed by invalid createdAt update
  await assertSucceeds(col.doc("proj_ok").set(validProjectPayload(ALICE_UID)));
  await assertFails(
    col.doc("proj_ok").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
