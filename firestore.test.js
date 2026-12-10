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
const CHARLIE_UID = "charlie_789";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("public_users").get());
  await assertFails(unauthDb.collection("posts").get());
  await assertFails(unauthDb.collection("stories").get());
  await assertFails(
    unauthDb.collection("public_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      username: "alice",
      usernameLower: "alice",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("PII Isolation: private users/{uid} readable/writable only by owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      soundEnabled: true,
      notificationsEnabled: true,
      darkModeEnabled: false,
      languageCode: "ar",
      blockedUids: [],
      savedPostIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      soundEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public profiles: owner can create/update; cross-user only followersCount", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("public_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Bobi",
      username: "alice_bobi",
      usernameLower: "alice_bobi",
      bio: "Warm coffee vibes",
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
      privateAccount: false,
      online: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot hijack Alice's bio
  await assertFails(
    bobDb.collection("public_users").doc(ALICE_UID).update({
      bio: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob can increment followersCount when following
  await assertSucceeds(
    bobDb.collection("public_users").doc(ALICE_UID).update({
      followersCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Posts, likes, and comments enforce author ownership and valid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice",
      mediaUrl: "https://example.com/photo.jpg",
      mediaType: "image",
      caption: "Hello Bobi!",
      likesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field / @DocumentId id injection
  await assertFails(
    aliceDb.collection("posts").doc("post_2").set({
      id: "post_2",
      authorId: ALICE_UID,
      authorName: "Alice",
      authorUsername: "alice",
      mediaUrl: "https://example.com/photo.jpg",
      mediaType: "image",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can like Alice's post and update likesCount, but cannot delete or edit caption
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      caption: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Chats and messages: member-isolated reads/queries and sender integrity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").set({
      memberUids: [ALICE_UID, BOB_UID],
      adminUids: [ALICE_UID],
      groupChat: false,
      title: "",
      lastMessage: "Hi Bob!",
      lastSenderId: ALICE_UID,
      mutedBy: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").set({
      chatId: "chat_ab",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      text: "Hi Bob!",
      createdAt: now,
    })
  );

  // Aligned memberUids query succeeds for Alice and Bob
  await assertSucceeds(
    bobDb.collection("chats").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("chat_ab")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Unfiltered query or non-member Charlie access fails
  await assertFails(charlieDb.collection("chats").doc("chat_ab").get());
  await assertFails(charlieDb.collection("chats").get());
  await assertFails(
    charlieDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").get()
  );
});

test("WebRTC Calls: strictly isolated to participantUids", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      calleeIds: [BOB_UID],
      participantUids: [ALICE_UID, BOB_UID],
      chatId: "chat_ab",
      callType: "video",
      status: "ringing",
      offerSdp: "v=0...",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
});
