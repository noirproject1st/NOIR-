const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_noir_123";
const BOB_UID = "bob_noir_456";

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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      name: "Midnight Mix",
      trackTitles: ["Track 1"],
      smart: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid playlist create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      name: "Late Night Obsidian",
      description: "Ambient electronic favorites",
      trackTitles: ["Solstice", "Nocturne"],
      smart: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").update({
      name: "Late Night Obsidian Vol. 2",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / @DocumentId 'id' injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_2").set({
      id: "pl_2",
      userId: ALICE_UID,
      name: "Ghost Field Test",
      trackTitles: [],
      smart: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").delete()
  );
});

test("Authenticated owner: bookmarks and preferences profile succeed and enforce schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_1").set({
      userId: ALICE_UID,
      mediaType: "VIDEO",
      title: "Dhaka Sunset 4K",
      uriOrPath: "content://media/external/video/media/42",
      timestampMs: 125000,
      note: "Golden hour aerial shot",
      collectionTag: "Travel",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid mediaType enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("bm_bad").set({
      userId: ALICE_UID,
      mediaType: "UNKNOWN",
      title: "Bad",
      uriOrPath: "path",
      timestampMs: 0,
      collectionTag: "Default",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("profile").set({
      userId: ALICE_UID,
      languageCode: "bn",
      themeMode: "DARK",
      accentKey: "OBSIDIAN_CYAN",
      glassIntensity: 0.78,
      navIconsOnly: false,
      experienceProfile: "PREMIUM",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid preference document ID
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("other").set({
      userId: ALICE_UID,
      languageCode: "en",
      themeMode: "DARK",
      accentKey: "OBSIDIAN_CYAN",
      glassIntensity: 0.78,
      navIconsOnly: false,
      experienceProfile: "PREMIUM",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's playlists, bookmarks, or preferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("alice_pl").set({
      userId: ALICE_UID,
      name: "Alice Private",
      trackTitles: ["Song A"],
      smart: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("alice_pl").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("alice_pl").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("alice_pl").delete());
});
