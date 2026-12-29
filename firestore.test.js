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

function validSessionPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    mode: "SOCRATIC_CBT",
    title: "Reestructuración inicial",
    status: "IN_PROGRESS",
    stage: "INTAKE_EVENT",
    activeActor: "SOCRATIC_CBT",
    triggerEvent: "",
    automaticThought: "",
    primaryEmotion: "",
    initialIntensity: 0,
    evidenceSummary: "",
    utilitySummary: "",
    worstCaseSummary: "",
    userConclusion: "",
    finalEmotion: "",
    finalIntensity: 0,
    concreteAction: "",
    actionDone: false,
    detectedPatterns: [],
    overanalysisCount: 0,
    impulseType: "NONE",
    handoverTriggered: false,
    regulationTechnique: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMessagePayload(uid, sessionId, overrides = {}) {
  return {
    userId: uid,
    sessionId,
    sender: "USER",
    author: "Tú",
    content: "Hoy me sentí abrumado en la reunión.",
    stageTag: "INTAKE_EVENT",
    seqOrder: 1,
    createdAt: new Date(Date.now() - 2000),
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

test("Unauthenticated user cannot read or write sessions or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/sessions`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").set(validSessionPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/sessions/sess_1/messages`)
      .doc("msg_1")
      .set(validMessagePayload(ALICE_UID, "sess_1"))
  );
});

test("Owner can create, update, seal, toggle actionDone, and delete session", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sessRef = aliceDb.collection(`users/${ALICE_UID}/sessions`).doc("sess_cbt_1");

  await assertSucceeds(sessRef.set(validSessionPayload(ALICE_UID)));

  // Partial update advancing Socratic debate
  await assertSucceeds(
    sessRef.update({
      title: "Reunión laboral",
      triggerEvent: "Mi jefe no respondió mi correo",
      automaticThought: "Me van a despedir",
      primaryEmotion: "Ansiedad",
      initialIntensity: 85,
      stage: "DEBATE_EVIDENCE",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Complete session with behavioral seal
  await assertSucceeds(
    sessRef.update({
      status: "COMPLETED",
      stage: "COMPLETED",
      concreteAction: "Enviar seguimiento breve mañana a las 10am",
      finalIntensity: 35,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // After COMPLETED, general field mutation must fail (terminal state lock)
  await assertFails(
    sessRef.update({
      triggerEvent: "Intento de alterar historial",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // After COMPLETED, toggling actionDone IS allowed!
  await assertSucceeds(
    sessRef.update({
      actionDone: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can list sessions ordered by updatedAt desc
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sessions`).orderBy("updatedAt", "desc").get()
  );

  // Reject ghost field / @DocumentId 'id' on create
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_ghost")
      .set(validSessionPayload(ALICE_UID, { id: "sess_ghost" }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_future")
      .set(validSessionPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) }))
  );

  // Reject cross-user immutable mutation
  await assertFails(
    sessRef.update({
      mode: "FREUD_DIVAN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to sessions and messages is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${BOB_UID}/sessions`).doc("bob_sess").set(validSessionPayload(BOB_UID));
    await db
      .collection(`users/${BOB_UID}/sessions/bob_sess/messages`)
      .doc("bob_msg")
      .set(validMessagePayload(BOB_UID, "bob_sess"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/sessions`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/sessions`).doc("bob_sess").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/sessions`).doc("bob_sess").update({ actionDone: true, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/sessions/bob_sess/messages`).get());
});

test("Messages subcollection is append-only and enforces ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sessId = "sess_freud_1";
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc(sessId)
      .set(validSessionPayload(ALICE_UID, { mode: "FREUD_DIVAN", stage: "FREUD_EXPLORE", activeActor: "FREUD" }))
  );

  const msgRef = aliceDb.collection(`users/${ALICE_UID}/sessions/${sessId}/messages`).doc("msg_1");
  await assertSucceeds(msgRef.set(validMessagePayload(ALICE_UID, sessId)));

  // Reject updates to existing message transcript
  await assertFails(msgRef.update({ content: "Texto alterado" }));

  // Reject mismatched sessionId in message payload
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions/${sessId}/messages`)
      .doc("msg_bad")
      .set(validMessagePayload(ALICE_UID, "other_sess"))
  );

  // List ordered by seqOrder succeeds
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sessions/${sessId}/messages`).orderBy("seqOrder", "asc").get()
  );

  // Delete allowed for owner cleanup
  await assertSucceeds(msgRef.delete());
});
