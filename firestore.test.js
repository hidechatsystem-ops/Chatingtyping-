const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("userDirectory").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("conversations").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("calls").where("participantUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("stories").where("active", "==", true).get());
});

test("Private user profile & backups: owner CRUD succeeds, cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      statusMessage: "Available on ChatingTyping",
      chatTheme: "NEON_PURPLE",
      privacyLastSeen: "EVERYONE",
      privacyReadReceipts: true,
      privacyProfilePhoto: "EVERYONE",
      privacyAppLock: false,
      defaultDisappearingHours: 0,
      online: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial update allowed (including fcmToken)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      chatTheme: "CYBER_PINK",
      privacyReadReceipts: false,
      fcmToken: "fcm_test_token_12345",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Backup subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("bkp_1").set({
      userId: ALICE_UID,
      label: "Encrypted Cloud Backup (1 chats)",
      chatCount: 1,
      messageCount: 12,
      themeSnapshot: "CYBER_PINK",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").get());

  // Private AI chat history (aiMessages subcollection with USER and AI roles)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiMessages").doc("ai_1").set({
      userId: ALICE_UID,
      conversationSessionId: "default",
      role: "USER",
      text: "Darbhanga aur Sakri ke bare me batao",
      sourceUrls: [],
      sourceTitles: [],
      failed: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiMessages").doc("ai_reply_1").set({
      userId: ALICE_UID,
      conversationSessionId: "default",
      role: "AI",
      text: "Darbhanga aur Sakri Mithilanchal ke pramukh kshetra hain.",
      sourceUrls: ["https://darbhanga.nic.in"],
      sourceTitles: ["Darbhanga District"],
      failed: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiMessages").doc("ai_1").update({
      text: "Darbhanga aur Sakri Mithilanchal ke pramukh kshetra hain.",
      failed: false,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("aiMessages").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("aiMessages").doc("ai_2").set({
      userId: BOB_UID,
      conversationSessionId: "default",
      role: "USER",
      text: "Cross-user injection",
      sourceUrls: [],
      sourceTitles: [],
      failed: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User directory: discoverable query succeeds, unfiltered list denied, spoofed write denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("userDirectory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      statusMessage: "Online",
      discoverable: true,
      online: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bobDb.collection("userDirectory").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("userDirectory").get());
  await assertFails(
    bobDb.collection("userDirectory").doc(ALICE_UID).update({ displayName: "Spoofed" })
  );
});

test("Conversations & messages: members can chat/react/edit/vote, non-members denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").set({
      title: "My Love",
      groupChat: false,
      memberUids: [ALICE_UID, BOB_UID],
      adminUid: ALICE_UID,
      avatarEmoji: "💜",
      lastMessageText: "Hey!",
      lastMessageSenderId: ALICE_UID,
      lastMessageAt: past,
      disappearingHours: 24,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Member query succeeds, unfiltered query fails, non-member read fails
  await assertSucceeds(
    bobDb.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("conversations").get());
  await assertFails(charlieDb.collection("conversations").doc("conv_1").get());

  // Send message (no @DocumentId 'id' field)
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      conversationId: "conv_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Hello Jaan ❤️",
      messageType: "TEXT",
      reactions: {},
      edited: false,
      deleted: false,
      readBy: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject ghost 'id' field
  await assertFails(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_2").set({
      id: "msg_2",
      conversationId: "conv_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      text: "Invalid",
      messageType: "TEXT",
      edited: false,
      deleted: false,
      readBy: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob can react, but cannot edit Alice's text
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      reactions: { [BOB_UID]: "❤️" },
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "Tampered",
      edited: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can edit her own message with editedAt
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "Hello Jaan 💜",
      edited: true,
      editedAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Member (Bob) can pin and unpin a message in conv_1; non-member (Charlie) denied
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").update({
      pinnedMessageId: "msg_1",
      pinnedMessageText: "Hello Jaan 💜",
      pinnedMessageSenderName: "Alice",
      pinnedByUid: BOB_UID,
      pinnedAt: new Date(Date.now() - 350),
      updatedAt: new Date(Date.now() - 350),
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").update({
      pinnedMessageId: "msg_1",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Per-user Favorites & Delete for Me: Bob can favorite & delete for himself only; Alice cannot touch Bob's subcollections
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("favorites").doc("msg_1").set({
      userId: BOB_UID,
      conversationId: "conv_1",
      conversationTitle: "My Love",
      messageId: "msg_1",
      senderId: ALICE_UID,
      senderName: "Alice",
      text: "Hello Jaan 💜",
      messageType: "TEXT",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("favorites").get());

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("deletedMessages").doc("msg_1").set({
      userId: BOB_UID,
      conversationId: "conv_1",
      messageId: "msg_1",
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("deletedMessages").get());

  // Bob CANNOT Delete for Everyone or Delete Forever on Alice's message
  await assertFails(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "This message was deleted",
      messageType: "TEXT",
      deleted: true,
      reactions: {},
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").delete()
  );

  // Alice CAN Delete for Everyone on her own message and then Delete Forever
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "This message was deleted",
      messageType: "TEXT",
      deleted: true,
      reactions: {},
      updatedAt: new Date(Date.now() - 150),
    })
  );
  // Editing an already deleted message is blocked
  await assertFails(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").update({
      text: "Resurrected",
      edited: true,
      deleted: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Member message list query succeeds, non-member get/unfiltered list/cross-user query denied
  await assertSucceeds(
    bobDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc("conv_1").collection("messages")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );

  // Alice CAN Delete Forever on her own message
  await assertSucceeds(
    aliceDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").delete()
  );
});

test("WebRTC calls & ICE candidates: signaling lifecycle & terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerId: ALICE_UID,
      callerName: "Alice",
      conversationId: "conv_1",
      participantUids: [ALICE_UID, BOB_UID],
      callType: "VIDEO",
      status: "RINGING",
      offerSdp: "v=0...",
      durationSeconds: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("cand_1").set({
      senderId: ALICE_UID,
      participantUids: [ALICE_UID, BOB_UID],
      sdpMid: "0",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 UDP 2122252543 192.168.1.2 50000 typ host",
      createdAt: past,
    })
  );

  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "CONNECTED",
      answerSdp: "v=0 answer...",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(charlieDb.collection("calls").doc("call_1").get());

  // End call -> terminal state locked
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSeconds: 42,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("calls").doc("call_1").update({
      status: "CONNECTED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Stories: active query succeeds, viewer tracking allowed, cross-user edit denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Neon night ✨",
      backgroundTheme: "NEON_PURPLE",
      viewerUids: [],
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bobDb.collection("stories").where("active", "==", true).get());
  await assertFails(bobDb.collection("stories").get());

  // Bob can record view
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      viewerUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot alter Alice's caption
  await assertFails(
    bobDb.collection("stories").doc("story_1").update({
      caption: "Hacked story",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Friend requests & follow edges: participant scoping and zero-trust validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Alice sends friend request to Bob
  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(`${ALICE_UID}_${BOB_UID}`).set({
      fromUid: ALICE_UID,
      fromName: "Alice",
      toUid: BOB_UID,
      toName: "Bob",
      status: "PENDING",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice cannot self-accept her outgoing request; Charlie cannot read it
  await assertFails(
    aliceDb.collection("friendRequests").doc(`${ALICE_UID}_${BOB_UID}`).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(charlieDb.collection("friendRequests").doc(`${ALICE_UID}_${BOB_UID}`).get());

  // Bob accepts the request
  await assertSucceeds(
    bobDb.collection("friendRequests").doc(`${ALICE_UID}_${BOB_UID}`).update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Follow edge: Alice follows Bob
  await assertSucceeds(
    aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).set({
      followerUid: ALICE_UID,
      followingUid: BOB_UID,
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: past,
    })
  );
  await assertSucceeds(
    bobDb.collection("follows").where("participantUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).get());
  await assertSucceeds(aliceDb.collection("follows").doc(`${ALICE_UID}_${BOB_UID}`).delete());
});
