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

function sampleModProfile(uid, ts) {
  return {
    userId: uid,
    name: "ARM64 Release Slim",
    applicationIdSuffix: ".mod",
    versionNameOverride: "1.2.0-mod",
    versionCodeDelta: 1,
    buildType: "release",
    selectedAbis: ["arm64-v8a"],
    stripDebugMetadata: true,
    stripSignatures: true,
    injectBuildStamp: true,
    compressionLevel: 9,
    minifyEnabled: true,
    shrinkResources: true,
    crunchPngs: false,
    abiSplitsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleBuildRecord(uid, ts) {
  return {
    userId: uid,
    packageName: "com.example.sample",
    displayName: "SampleApp",
    outputFileName: "com.example.sample_v11_mod.apk",
    originalBytes: 8400000,
    modifiedBytes: 5100000,
    savedBytes: 3300000,
    removedCount: 12,
    addedCount: 1,
    modifiedCount: 4,
    keptCount: 310,
    buildType: "release",
    compressionLevel: 9,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write modProfiles or buildRecords", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("modProfiles").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").set(sampleModProfile(ALICE_UID, ts))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("buildRecords").get());
});

test("Authenticated owner can create, list, partial update, and delete modProfiles", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").set(sampleModProfile(ALICE_UID, created))
  );

  // List subcollection matches Kotlin repository query
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("modProfiles").get()
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").update({
      name: "ARM64 Max Compress",
      compressionLevel: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' ghost field or extra keys
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_2").set({
      ...sampleModProfile(ALICE_UID, created),
      id: "prof_2",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_3").set(
      sampleModProfile(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Owner can delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").delete()
  );
});

test("Authenticated user can create, list, and delete buildRecords", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("buildRecords").doc("rec_1").set(sampleBuildRecord(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("buildRecords").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("buildRecords").doc("rec_1").delete()
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice collections", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").set(sampleModProfile(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("buildRecords").doc("rec_1").set(sampleBuildRecord(ALICE_UID, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("modProfiles").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("modProfiles").doc("prof_1").update({ name: "Hijack" })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("buildRecords").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("buildRecords").doc("rec_1").delete());
});
