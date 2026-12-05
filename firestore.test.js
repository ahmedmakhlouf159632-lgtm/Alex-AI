const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice",
    preferredLanguage: "en",
    dailyGoalMinutes: 10,
    streakDays: 2,
    knowledgePoints: 40,
    repairedGapsCount: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSession(uid, ts) {
  return {
    userId: uid,
    subject: "Algebra",
    language: "en",
    originalQuestion: "Simplify -2(x - 5) + 3x",
    studentAttempt: "-2x - 10 + 3x = x - 10",
    imageAttached: false,
    imageSummaryNote: "",
    diagnosticStatus: "diagnosed",
    confidenceLevel: "high",
    foundationalRule: "Negative Sign Distribution",
    skillNodeId: "negative_sign_distribution",
    suspectedDivergenceStep: "-2(x - 5) -> -2x - 10",
    exactStudentEvidence: "Wrote -2x - 10 when distributing -2 across (x - 5)",
    whatDidCorrectly: "Correctly multiplied -2 * x and combined like terms -2x + 3x = x.",
    reverseCauseExplanation: "Working backward from x - 10, the -10 came from -2 * (-5) evaluated as -10 instead of +10.",
    downstreamEffects: "Final constant term became -10 instead of +10.",
    rescueCapsuleExplanation: "Multiplying two negative signs yields a positive product.",
    workedMiniExample: "-3(y - 4) = -3y + 12",
    microPracticeQuestion: "Expand -4(m - 2)",
    practiceHint: "Multiply -4 by -2 carefully.",
    nextStudentAction: "Complete the micro-practice, then retry -2(x - 5) + 3x.",
    clarificationRequest: "",
    practicePassed: false,
    practiceAttemptsCount: 0,
    retryCompleted: false,
    studentRetryWork: "",
    topic: "Distributive Property with Negative Factors",
    difficultyLevel: "intermediate",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSkill(uid, skillId, ts) {
  return {
    userId: uid,
    skillId,
    skillTitleEn: "Negative Sign Distribution",
    skillTitleAr: "توزيع الإشارة السالبة",
    subject: "Algebra",
    masteryState: "needs_practice",
    gapsObservedCount: 1,
    successfulRepairsCount: 0,
    lastEvidenceSummary: "Observed sign error in -2(x - 5)",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validNote(uid, ts) {
  return {
    userId: uid,
    subject: "Algebra",
    ruleTitle: "Negative Sign Distribution",
    ruleSummary: "-a(b - c) = -ab + ac",
    workedExample: "-3(y - 4) = -3y + 12",
    personalNote: "Check signs before combining like terms.",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validGuidedSession(uid, ts) {
  return {
    userId: uid,
    subject: "Algebra",
    language: "en",
    originalQuestion: "Solve 2(x - 3) = 10",
    attachmentsCount: 0,
    attachmentsSummary: "",
    needsClarification: false,
    clarificationRequest: "",
    detectedSubject: "Algebra",
    relevantConcept: "Linear Equation Balancing",
    skillNodeId: "linear_equation_balancing",
    understandExplanation: "We want the value of x that makes both sides equal.",
    givenInfo: "2(x - 3) = 10",
    whatIsAsked: "Find x",
    approachName: "Isolate the grouped factor first",
    approachWhy: "Dividing both sides by 2 simplifies the equation immediately.",
    foundationalPrerequisites: "Inverse operations on equations",
    firstStepPrompt: "Divide both sides of 2(x - 3) = 10 by 2.",
    firstStepReason: "Undoing the outer multiplication removes the parentheses cleanly.",
    nextStudentPrompt: "What equation do you get after dividing both sides by 2?",
    suggestedChoices: ["x - 3 = 5", "x - 3 = 20", "2x - 3 = 10"],
    currentStepIndex: 1,
    completedStepsLog: [],
    latestCoachingFeedback: "",
    understandingEvaluationPrompt: "Explain why dividing both sides by 2 kept the equation balanced.",
    finalUnderstandingPassed: false,
    guidedStatus: "active",
    difficultyLevel: "foundational",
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
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("diagnostic_sessions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("skill_mastery").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("formula_notes").get());
});

test("Owner can create and partially update profile; rejects ghost fields and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "ar",
      knowledgePoints: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (Shadow Update test)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, new Date(Date.now() + 60000)))
  );
});

test("Owner can create diagnostic session, pass practice, and complete retry; terminal state locks further updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 10000);
  const sessionRef = aliceDb.collection("users").doc(ALICE_UID).collection("diagnostic_sessions").doc("sess_1");

  await assertSucceeds(sessionRef.set(validSession(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagnostic_sessions").orderBy("createdAt", "desc").get()
  );

  // Reject payload containing redundant @DocumentId `id` key
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagnostic_sessions").doc("sess_bad").set({
      ...validSession(ALICE_UID, ts),
      id: "sess_bad",
    })
  );

  // Practice update succeeds
  await assertSucceeds(
    sessionRef.update({
      practicePassed: true,
      practiceAttemptsCount: 1,
      diagnosticStatus: "diagnosed",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Retry completion transitions to terminal repaired state
  await assertSucceeds(
    sessionRef.update({
      retryCompleted: true,
      studentRetryWork: "-2(x - 5) + 3x = -2x + 10 + 3x = x + 10",
      diagnosticStatus: "repaired",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock rejects subsequent edits
  await assertFails(
    sessionRef.update({
      practiceAttemptsCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's sessions, skills, or notes", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts));
    await adminDb.collection("users").doc(ALICE_UID).collection("diagnostic_sessions").doc("s1").set(validSession(ALICE_UID, ts));
    await adminDb.collection("users").doc(ALICE_UID).collection("skill_mastery").doc("neg_dist").set(validSkill(ALICE_UID, "neg_dist", ts));
    await adminDb.collection("users").doc(ALICE_UID).collection("formula_notes").doc("n1").set(validNote(ALICE_UID, ts));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("diagnostic_sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("skill_mastery").doc("neg_dist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("formula_notes").doc("n1").delete());
});

test("Owner can manage skill_mastery and formula_notes with strict schema enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 4000);
  const skillRef = aliceDb.collection("users").doc(ALICE_UID).collection("skill_mastery").doc("negative_sign_distribution");
  const noteRef = aliceDb.collection("users").doc(ALICE_UID).collection("formula_notes").doc("note_1");

  await assertSucceeds(skillRef.set(validSkill(ALICE_UID, "negative_sign_distribution", ts)));
  await assertSucceeds(
    skillRef.update({
      masteryState: "improving",
      successfulRepairsCount: 1,
      lastEvidenceSummary: "Passed micro-practice & independent retry",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(noteRef.set(validNote(ALICE_UID, ts)));
  await assertSucceeds(
    noteRef.update({
      personalNote: "Remember: minus times minus equals plus!",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(noteRef.delete());
});

test("Owner can create, step through, and complete guided_sessions; blocks cross-user, ghost keys, and post-completion edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 8000);
  const guidedRef = aliceDb.collection("users").doc(ALICE_UID).collection("guided_sessions").doc("guide_1");

  await assertSucceeds(guidedRef.set(validGuidedSession(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("guided_sessions").orderBy("createdAt", "desc").get()
  );

  // Reject cross-user access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("guided_sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("guided_sessions").doc("guide_1").get());

  // Advance step in Step 3
  await assertSucceeds(
    guidedRef.update({
      currentStepIndex: 2,
      completedStepsLog: ["Step 1: x - 3 = 5"],
      nextStudentPrompt: "Now how do you isolate x from x - 3 = 5?",
      suggestedChoices: ["Add 3 to both sides", "Subtract 3 from both sides"],
      latestCoachingFeedback: "Nice job dividing both sides by 2!",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Complete Step 4 (terminal lock)
  await assertSucceeds(
    guidedRef.update({
      finalUnderstandingPassed: true,
      guidedStatus: "completed",
      latestCoachingFeedback: "Great explanation of inverse balance!",
      completedStepsLog: ["Step 1: x - 3 = 5", "Step 2: x = 8"],
      currentStepIndex: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Subsequent mutation rejected by terminal state lock
  await assertFails(
    guidedRef.update({
      currentStepIndex: 4,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid difficultyLevel rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("guided_sessions").doc("guide_bad_diff").set({
      ...validGuidedSession(ALICE_UID, ts),
      difficultyLevel: "genius_invalid",
    })
  );
});
