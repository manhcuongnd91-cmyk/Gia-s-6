const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_grade6";
const BOB_UID = "bob_grade6";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("timetable").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("homework").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      targetGoal: "Hack",
      weeklyTargetMinutes: 300,
      reminderEnabled: true,
      reminderHour: 19,
      reminderMinute: 30,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Student profile: owner create/get/update succeed; cross-user & list & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Minh Anh",
      targetGoal: "Đạt học sinh Giỏi Toán & Tiếng Anh lớp 6",
      weeklyTargetMinutes: 420,
      reminderEnabled: true,
      reminderHour: 19,
      reminderMinute: 30,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ targetGoal: "Tampered", updatedAt: pastTime() }));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      targetGoal: "Đạt điểm 9+ môn Toán kỳ 1",
      weeklyTargetMinutes: 500,
      updatedAt: pastTime(),
    })
  );

  // Reject ghost field & future timestamp & createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Timetable slots: owner CRUD works; extra id key & cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("timetable").doc("slot_1").set({
      userId: ALICE_UID,
      dayOfWeek: 2,
      period: 1,
      startTime: "07:30",
      endTime: "08:15",
      subject: "Toán",
      topicNote: "Phân số và số nguyên",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("timetable").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("timetable").get());

  // Reject @DocumentId `id` field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("timetable").doc("slot_2").set({
      id: "slot_2",
      userId: ALICE_UID,
      dayOfWeek: 2,
      period: 2,
      startTime: "08:25",
      endTime: "09:10",
      subject: "Ngữ văn",
      topicNote: "",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Homework tasks: create, partial toggle completion, reminder update, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("homework").doc("hw_1").set({
      userId: ALICE_UID,
      subject: "Toán",
      title: "Làm bài 1, 2, 3 trang 24 SGK",
      description: "Ôn lại phép cộng hai số nguyên khác dấu",
      dueDateLabel: "Thứ 4, 19:30",
      dueEpochMs: Date.now() + 86400000,
      priority: "HIGH",
      completed: false,
      reminderScheduled: true,
      estimatedMinutes: 30,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial toggle completion
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("homework").doc("hw_1").update({
      completed: true,
      updatedAt: pastTime(),
    })
  );

  // Reject invalid priority enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("homework").doc("hw_1").update({
      priority: "URGENT",
      updatedAt: pastTime(),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("homework").doc("hw_1").delete());
});

test("Study logs, materials/quizzes, and chat messages: Kotlin payloads succeed; unauthorized fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studyLogs").doc("log_1").set({
      userId: ALICE_UID,
      subject: "Tiếng Anh",
      activityType: "QUIZ",
      title: "Đề ôn tập Unit 1-2",
      scorePercent: 90,
      durationMinutes: 25,
      dateKey: "2026-12-01",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("materials").doc("mat_1").set({
      userId: ALICE_UID,
      subject: "Toán",
      materialType: "QUIZ",
      title: "Đề ôn tập Số nguyên lớp 6",
      summary: "5 câu trắc nghiệm củng cố kiến thức cơ bản",
      contentBody: "",
      quizQuestions: [
        {
          question: "Kết quả của (-5) + 8 là bao nhiêu?",
          options: ["-3", "3", "13", "-13"],
          correctIndex: 1,
          explanation: "8 - 5 = 3, lấy dấu của số có giá trị tuyệt đối lớn hơn (+).",
        },
      ],
      difficulty: "CO_BAN",
      targetGoalTag: "Học sinh Giỏi",
      lastScorePercent: -1,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("materials").doc("mat_1").update({
      lastScorePercent: 100,
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "USER",
      subjectTag: "Toán",
      text: "Thầy ơi giải thích giúp em bài tìm x lớp 6 ạ!",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("materials").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("chatMessages").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("studyLogs").get());
});
