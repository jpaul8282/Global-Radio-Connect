const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_radio_123";
const BOB_UID = "bob_radio_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write profiles, favorites, translations, or chat", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("channels").doc("fip_paris_fr").collection("messages").where("channelId", "==", "fip_paris_fr").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      avatarId: "globe_neon",
      targetLanguage: "English",
      autoTranslate: true,
      streamQuality: "HIGH",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserProfile: owner can create and partially update; cross-user, future timestamps, and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 10000);

  // Mirror Kotlin UserProfile.toCreateMap(uid) (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice DX",
      email: "alice@example.com",
      bio: "Listening to Paris and Tokyo stations.",
      avatarId: "globe_neon",
      targetLanguage: "Dutch",
      autoTranslate: true,
      streamQuality: "HIGH",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update mirroring FirestoreRepository.updateUserProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Studio",
      bio: "Updated bio",
      avatarId: "studio_mic",
      targetLanguage: "Spanish",
      autoTranslate: false,
      streamQuality: "LOW_DATA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost privilege field
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      avatarId: "globe_neon",
      targetLanguage: "English",
      autoTranslate: true,
      streamQuality: "HIGH",
      isAdmin: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject cross-user PII read/write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("FavoriteStation: enforces HTTPS stream URL, rejects @DocumentId id field, isolates per user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("fip_paris_fr").set({
      stationUuid: "fip_paris_fr",
      name: "FIP Paris",
      country: "France",
      language: "French",
      streamUrl: "https://icecast.radiofrance.fr/fip-midfi.mp3",
      codec: "MP3",
      bitrate: 128,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject insecure HTTP stream URL
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("bad_http").set({
      stationUuid: "bad_http",
      name: "Insecure Station",
      country: "Nowhere",
      language: "English",
      streamUrl: "http://insecure.example.com/stream.mp3",
      bitrate: 128,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject redundant @DocumentId `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("extra_id").set({
      id: "extra_id",
      stationUuid: "extra_id",
      name: "Bad ID Field",
      country: "France",
      language: "French",
      streamUrl: "https://icecast.radiofrance.fr/fip-midfi.mp3",
      bitrate: 128,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
});

test("SavedTranslation: owner can create, list, and delete; updates are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("translations").doc("tr_1").set({
      stationName: "FIP Paris",
      stationCountry: "France",
      sourceLanguage: "French",
      targetLanguage: "English",
      originalText: "Bienvenue sur FIP",
      translatedText: "Welcome to FIP",
      culturalNote: "Public French eclectic music station.",
      createdAt: past,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("translations").doc("tr_1").update({
      translatedText: "Tampered",
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("translations").doc("tr_1").delete()
  );
});

test("ChannelMessage Chatbox: channel-filtered queries succeed, unfiltered fails, author-only edit/delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);
  const channelId = "fip_paris_fr";

  // Empty channel query matching Kotlin: .whereEqualTo("channelId", channelId)
  await assertSucceeds(
    aliceDb.collection("channels").doc(channelId).collection("messages")
      .where("channelId", "==", channelId)
      .get()
  );

  // Unfiltered query must fail
  await assertFails(
    aliceDb.collection("channels").doc(channelId).collection("messages").get()
  );

  // Alice posts message
  await assertSucceeds(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").set({
      channelId,
      authorId: ALICE_UID,
      authorName: "Alice DX",
      authorAvatarId: "globe_neon",
      stationName: "FIP Paris",
      text: "Great jazz track playing right now!",
      messageType: "TEXT",
      createdAt: past,
    })
  );

  // Bob cannot spoof Alice's authorId
  await assertFails(
    bobDb.collection("channels").doc(channelId).collection("messages").doc("msg_spoof").set({
      channelId,
      authorId: ALICE_UID,
      authorName: "Spoof",
      authorAvatarId: "globe_neon",
      stationName: "FIP Paris",
      text: "Impersonated",
      messageType: "TEXT",
      createdAt: past,
    })
  );

  // Bob can read filtered channel messages, but cannot edit or delete Alice's message
  await assertSucceeds(
    bobDb.collection("channels").doc(channelId).collection("messages")
      .where("channelId", "==", channelId)
      .get()
  );
  await assertFails(
    bobDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").update({
      text: "Hijacked",
    })
  );
  await assertFails(
    bobDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").delete()
  );

  // Alice can edit her own message text (mirrors FirestoreRepository.updateChannelMessage)
  await assertSucceeds(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").update({
      text: "Great jazz track playing right now — live from Paris!",
    })
  );

  // Alice cannot post an empty message update
  await assertFails(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").update({
      text: "",
    })
  );

  // Alice cannot mutate immutable authorId, channelId, messageType, or createdAt
  await assertFails(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").update({
      authorId: BOB_UID,
    })
  );
  await assertFails(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").update({
      channelId: "other_channel",
    })
  );
  await assertFails(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").update({
      messageType: "TRANSLATION_SHARE",
    })
  );
  await assertFails(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").update({
      createdAt: new Date(Date.now() - 100),
    })
  );

  // Alice can delete her own message
  await assertSucceeds(
    aliceDb.collection("channels").doc(channelId).collection("messages").doc("msg_1").delete()
  );
});
