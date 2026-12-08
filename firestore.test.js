const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid, now, overrides = {}) {
  return {
    userId: uid,
    playerCode: "PK-849210",
    displayName: "Zainab Khan",
    avatarIndex: 0,
    frameId: "royal_gold",
    accountType: "GUEST",
    linkedEmail: "",
    level: 1,
    xp: 0,
    coins: 5000,
    diamonds: 50,
    matchesPlayed: 0,
    wins: 0,
    captures: 0,
    winStreak: 0,
    dailyStreakDay: 0,
    lastDailyClaimDayKey: "",
    lastWheelSpinDayKey: "",
    unlockedSkins: ["ivory_gold", "royal_emerald"],
    equippedDiceSkin: "ivory_gold",
    equippedBoardSkin: "royal_emerald",
    soundEnabled: true,
    musicEnabled: true,
    hapticsEnabled: true,
    autoMoveEnabled: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMatchRoom(hostUid, now) {
  return {
    roomCode: "PK4829",
    hostUid,
    status: "WAITING",
    maxPlayers: 4,
    entryStake: 500,
    memberUids: [hostUid],
    playerNames: ["Zainab Khan"],
    playerAvatars: [0],
    currentTurnIndex: 0,
    lastDiceValue: 0,
    consecutiveSixes: 0,
    winnerIndex: -1,
    boardTokensFlat: new Array(16).fill(-1),
    turnNonce: 0,
    turnDurationSec: 15,
    forfeitedUids: [],
    turnStartedAt: now,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, now)));
  await assertFails(unauthDb.collection("leaderboard").where("publicEntry", "==", true).get());
  await assertFails(unauthDb.collection("match_rooms").where("status", "==", "WAITING").get());
  await assertFails(unauthDb.collection("friend_requests").where("toUid", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("match_invites").where("toUid", "==", ALICE_UID).get());
});

test("User profile: owner create, partial update, cross-user denial & shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, now)));

  // Partial update on mutable fields succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 7500,
      wins: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification or shadow admin field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 0, updatedAt: new Date(Date.now() - 500) }));
});

test("Guest profile creation, anonymous restrictions, upgrade to Google/Email, and match_history isolation", async () => {
  const GUEST_UID = "anon_guest_uid_1";
  const anonDb = testEnv.authenticatedContext(GUEST_UID, {
    firebase: { sign_in_provider: "anonymous" },
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Anonymous guest cannot forge GOOGLE accountType or inflated coins/wins on create
  await assertFails(
    anonDb.collection("users").doc(GUEST_UID).set(
      validUserProfile(GUEST_UID, now, { playerCode: "123G-847291", accountType: "GOOGLE", linkedEmail: "fake@example.com" })
    )
  );
  await assertFails(
    anonDb.collection("users").doc(GUEST_UID).set(
      validUserProfile(GUEST_UID, now, { playerCode: "123G-847291", coins: 9999999 })
    )
  );

  // Valid anonymous guest profile with 123G- ID succeeds
  await assertSucceeds(
    anonDb.collection("users").doc(GUEST_UID).set(
      validUserProfile(GUEST_UID, now, { playerCode: "123G-847291", displayName: "Guest Shaheen 482", accountType: "GUEST", linkedEmail: "" })
    )
  );

  // Owner can append immutable match_history; cross-user read & updates/deletes denied
  await assertSucceeds(
    anonDb.collection("users").doc(GUEST_UID).collection("match_history").doc("m_1").set({
      userId: GUEST_UID,
      modeLabel: "Vs Smart Bots",
      won: true,
      entryStake: 500,
      netCoins: 1500,
      captures: 3,
      xpEarned: 250,
      offlineRecorded: true,
      playedAtMs: Date.now() - 3000,
      createdAt: now,
    })
  );
  await assertSucceeds(anonDb.collection("users").doc(GUEST_UID).collection("match_history").get());
  await assertFails(bobDb.collection("users").doc(GUEST_UID).collection("match_history").get());
  await assertFails(
    anonDb.collection("users").doc(GUEST_UID).collection("match_history").doc("m_1").update({ won: false })
  );
  await assertFails(
    anonDb.collection("users").doc(GUEST_UID).collection("match_history").doc("m_1").delete()
  );

  // Alice Guest -> Email upgrade preserves playerCode & rejects downgrade back to GUEST
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validUserProfile(ALICE_UID, now, { playerCode: "123G-112233", displayName: "Guest Falcon 123", accountType: "GUEST", linkedEmail: "" })
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountType: "EMAIL",
      linkedEmail: "shaheen@example.com",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountType: "GUEST",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Subcollections: append-only transactions, friends, notifications isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      title: "Starter Bonus",
      currency: "COINS",
      amount: 5000,
      category: "STARTER_BONUS",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      userId: ALICE_UID,
      friendUid: BOB_UID,
      friendPlayerCode: "PK-112233",
      friendName: "Bilal",
      friendAvatarIndex: 1,
      friendLevel: 5,
      status: "ONLINE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("friends").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      userId: ALICE_UID,
      title: "Welcome!",
      body: "Claim your Day 1 chest.",
      type: "REWARD",
      unread: true,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").update({ unread: false })
  );
});

test("Friend requests & match invites: sender create, recipient respond, mutual friend add", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const reqId = `${ALICE_UID}__${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(reqId).set({
      fromUid: ALICE_UID,
      fromPlayerCode: "PK-849210",
      fromName: "Zainab Khan",
      fromAvatarIndex: 0,
      fromLevel: 2,
      toUid: BOB_UID,
      toPlayerCode: "PK-112233",
      toName: "Bilal",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Sender cannot forge acceptance; recipient can query and accept
  await assertFails(aliceDb.collection("friend_requests").doc(reqId).update({ status: "ACCEPTED", updatedAt: now }));
  await assertSucceeds(bobDb.collection("friend_requests").where("toUid", "==", BOB_UID).get());
  await assertSucceeds(bobDb.collection("friend_requests").doc(reqId).update({ status: "ACCEPTED", updatedAt: now }));

  // Bob can write reciprocal friend record into Alice's friends subcollection only because friend_requests/{alice__bob} exists
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      userId: ALICE_UID,
      friendUid: BOB_UID,
      friendPlayerCode: "PK-112233",
      friendName: "Bilal",
      friendAvatarIndex: 1,
      friendLevel: 5,
      status: "ONLINE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Match invites
  await assertSucceeds(
    aliceDb.collection("match_invites").doc("inv_1").set({
      fromUid: ALICE_UID,
      fromName: "Zainab Khan",
      fromAvatarIndex: 0,
      toUid: BOB_UID,
      roomId: "room_1",
      roomCode: "PK4829",
      maxPlayers: 4,
      entryStake: 500,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("match_invites").where("toUid", "==", BOB_UID).get());
  await assertSucceeds(bobDb.collection("match_invites").doc("inv_1").update({ status: "ACCEPTED", updatedAt: now }));
});

test("Leaderboard: public query alignment and owner-only mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      playerCode: "PK-849210",
      displayName: "Zainab Khan",
      avatarIndex: 0,
      frameId: "royal_gold",
      level: 4,
      wins: 12,
      coins: 25000,
      status: "ONLINE",
      publicEntry: true,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("leaderboard").where("publicEntry", "==", true).get());
  await assertFails(bobDb.collection("leaderboard").get());
  await assertFails(bobDb.collection("leaderboard").doc(ALICE_UID).update({ wins: 999, updatedAt: now }));
});

test("Match rooms & queue: matchmaking join, synchronized move, leave & terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(aliceDb.collection("match_rooms").doc("room_1").set(validMatchRoom(ALICE_UID, now)));
  await assertSucceeds(bobDb.collection("match_rooms").where("status", "==", "WAITING").get());
  await assertFails(bobDb.collection("match_rooms").get());

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Zainab Khan", "Bilal"],
      playerAvatars: [0, 1],
      status: "PLAYING",
      turnStartedAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Alice updates board state and finishes match
  const updatedBoard = new Array(16).fill(-1);
  updatedBoard[0] = 56;
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_1").update({
      status: "FINISHED",
      winnerIndex: 0,
      boardTokensFlat: updatedBoard,
      turnNonce: 1,
      turnStartedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state locking: no further updates allowed once FINISHED
  await assertFails(
    bobDb.collection("match_rooms").doc("room_1").update({
      winnerIndex: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner Admin Registry & Logs: strictly locked to verified Owner, immutable audit trail", async () => {
  const OWNER_UID = "owner_uid_1";
  const OWNER_EMAIL = "pro3dfree2477@gmail.com";

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const unverifiedOwnerDb = testEnv.authenticatedContext(BOB_UID, { email: OWNER_EMAIL, email_verified: false }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true, owner: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Non-owner and unverified owner cannot create or read /admins
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      role: "OWNER",
      customClaimVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unverifiedOwnerDb.collection("admins").doc(BOB_UID).set({
      userId: BOB_UID,
      email: OWNER_EMAIL,
      role: "OWNER",
      customClaimVerified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified owner can bootstrap own admin doc & write immutable audit log
  await assertSucceeds(
    ownerDb.collection("admins").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: OWNER_EMAIL,
      role: "OWNER",
      customClaimVerified: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("admins").get());

  await assertSucceeds(
    ownerDb.collection("audit_logs").doc("log_1").set({
      actorUid: OWNER_UID,
      actorEmail: OWNER_EMAIL,
      action: "OWNER_LOGIN",
      targetId: OWNER_UID,
      details: "Owner verified session opened.",
      severity: "INFO",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("audit_logs").get());
  await assertFails(
    aliceDb.collection("audit_logs").doc("log_2").set({
      actorUid: ALICE_UID,
      actorEmail: "alice@example.com",
      action: "FORGED",
      targetId: ALICE_UID,
      details: "Attempted log write",
      severity: "INFO",
      createdAt: now,
    })
  );
  // Audit logs are strictly immutable (no update or delete even for owner)
  await assertFails(ownerDb.collection("audit_logs").doc("log_1").update({ details: "tampered" }));
  await assertFails(ownerDb.collection("audit_logs").doc("log_1").delete());

  // Security alert: player can report unauthorized attempt, cannot read list; owner can read
  await assertSucceeds(
    aliceDb.collection("security_alerts").doc("alert_1").set({
      actorUid: ALICE_UID,
      route: "owner_panel",
      reason: "Attempted direct access",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("security_alerts").get());
  await assertSucceeds(ownerDb.collection("security_alerts").get());

  // Dice control config: only owner can read/write
  await assertFails(aliceDb.collection("dice_control_config").doc("global_dev").get());
  await assertFails(
    aliceDb.collection("dice_control_config").doc("global_dev").set({
      enabled: true,
      forcedValue: 6,
      targetRoomId: "room_test",
      testAnimationSkin: "ivory_gold",
      updatedByUid: ALICE_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("dice_control_config").doc("global_dev").set({
      enabled: true,
      forcedValue: 6,
      targetRoomId: "room_test",
      testAnimationSkin: "ivory_gold",
      updatedByUid: OWNER_UID,
      updatedAt: now,
    })
  );
});

test("Player suspension lock, ADMIN_REWARD isolation, and Owner grants", async () => {
  const OWNER_UID = "owner_uid_1";
  const OWNER_EMAIL = "pro3dfree2477@gmail.com";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true, owner: true }).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, now)));

  // Regular user cannot self-suspend or forge ADMIN_REWARD ledger transaction
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      suspended: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_fake").set({
      userId: ALICE_UID,
      title: "Fake Admin Grant",
      currency: "COINS",
      amount: 999999,
      category: "ADMIN_REWARD",
      createdAt: now,
    })
  );

  // Verified Owner can grant coins + write ADMIN_REWARD transaction + notify player
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      coins: 15000,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_grant").set({
      userId: ALICE_UID,
      title: "Eid Promotional Bonus",
      currency: "COINS",
      amount: 10000,
      category: "ADMIN_REWARD",
      createdAt: now,
    })
  );

  // Verified Owner suspends Alice; once suspended, Alice cannot mutate her profile
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      suspended: true,
      suspensionReason: "Fair-play violation",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Renamed",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner unsuspends Alice; profile updates work again
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      suspended: false,
      suspensionReason: "",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Zainab Pro",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Dice Control strictly isolated to private testMatch rooms (blocked on public rooms)", async () => {
  const OWNER_UID = "owner_uid_1";
  const OWNER_EMAIL = "pro3dfree2477@gmail.com";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true, owner: true }).firestore();
  const now = new Date(Date.now() - 3000);

  // Regular player cannot create a testMatch room or enable testDiceEnabled
  await assertFails(
    aliceDb.collection("match_rooms").doc("cheat_room").set({
      ...validMatchRoom(ALICE_UID, now),
      testMatch: true,
      testDiceEnabled: true,
      forcedDiceValue: 6,
    })
  );

  // Public room created by Alice
  await assertSucceeds(aliceDb.collection("match_rooms").doc("public_room").set(validMatchRoom(ALICE_UID, now)));

  // Even verified Owner CANNOT enable test dice on a public competitive room (testMatch != true)
  await assertFails(
    ownerDb.collection("match_rooms").doc("public_room").update({
      testDiceEnabled: true,
      forcedDiceValue: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified Owner creates a private dev testMatch room and can attach controlled test dice there
  await assertSucceeds(
    ownerDb.collection("match_rooms").doc("dev_test_room").set({
      ...validMatchRoom(OWNER_UID, now),
      testMatch: true,
      testDiceEnabled: false,
      forcedDiceValue: 0,
      diceHistory: [],
    })
  );
  await assertSucceeds(
    ownerDb.collection("match_rooms").doc("dev_test_room").update({
      testDiceEnabled: true,
      forcedDiceValue: 6,
      diceHistory: [6],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Player reports, live events, reward configs, and announcements permissions", async () => {
  const OWNER_UID = "owner_uid_1";
  const OWNER_EMAIL = "pro3dfree2477@gmail.com";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true, owner: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice submits PAYMENT report
  await assertSucceeds(
    aliceDb.collection("player_reports").doc("rep_1").set({
      reporterUid: ALICE_UID,
      reporterName: "Zainab",
      targetUid: "",
      targetPlayerCode: "PK-112233",
      category: "PAYMENT",
      description: "Daily chest coins delayed after reconnect.",
      status: "OPEN",
      adminNote: "",
      resolvedByUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  // Bob cannot read or resolve Alice's report
  await assertFails(bobDb.collection("player_reports").doc("rep_1").get());
  await assertFails(
    bobDb.collection("player_reports").doc("rep_1").update({
      status: "RESOLVED",
      adminNote: "Fake resolve",
      resolvedByUid: BOB_UID,
      updatedAt: now,
    })
  );
  // Verified Owner resolves report; delete blocked
  await assertSucceeds(
    ownerDb.collection("player_reports").doc("rep_1").update({
      status: "RESOLVED",
      adminNote: "Credited manually.",
      resolvedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(ownerDb.collection("player_reports").doc("rep_1").delete());

  // Events, reward config & announcements: Owner writes, signed-in users read only
  await assertFails(
    aliceDb.collection("game_events").doc("ev_1").set({
      title: "Hack Event",
      subtitle: "Free coins",
      badge: "FAKE",
      rewardCoins: 100000,
      rewardDiamonds: 500,
      targetWins: 1,
      metricType: "WINS",
      active: true,
      updatedByUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("game_events").doc("ev_1").set({
      title: "Independence Cup",
      subtitle: "Win 5 online matches",
      badge: "LIVE EVENT",
      eventType: "TOURNAMENT",
      entryStake: 1000,
      rewardCoins: 5000,
      rewardDiamonds: 25,
      targetWins: 5,
      metricType: "WINS",
      startDateLabel: "Aug 14",
      endDateLabel: "Aug 20",
      participantCount: 120,
      active: true,
      updatedByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("game_events").get());

  await assertFails(
    aliceDb.collection("app_config").doc("rewards").set({
      welcomeCoins: 999999,
      dailyBaseCoins: 500,
      dailyGrandChestCoins: 15000,
      wheelJackpotCoins: 10000,
      matchWinXp: 250,
      maintenanceMode: false,
      serverStatus: "ONLINE",
      updatedByUid: ALICE_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    ownerDb.collection("app_config").doc("rewards").set({
      welcomeCoins: 5000,
      dailyBaseCoins: 600,
      dailyGrandChestCoins: 15000,
      wheelJackpotCoins: 10000,
      matchWinXp: 250,
      matchWinBonusCoins: 500,
      referralRewardCoins: 1200,
      supportedModes: ["ONLINE_2P", "ONLINE_4P", "VS_BOT"],
      notificationsEnabled: true,
      maintenanceMode: false,
      serverStatus: "ONLINE",
      updatedByUid: OWNER_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("app_config").doc("rewards").get());

  await assertSucceeds(
    ownerDb.collection("announcements").doc("ann_1").set({
      title: "Weekend Royale",
      message: "Double XP active across all 4P rooms!",
      priority: "EVENT",
      active: true,
      createdByUid: OWNER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("announcements").get());
  await assertFails(
    aliceDb.collection("announcements").doc("ann_2").set({
      title: "Spoof",
      message: "Spoof announcement",
      priority: "INFO",
      active: true,
      createdByUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Global transactions collectionGroup audit read allowed for Owner only", async () => {
  const OWNER_UID = "owner_uid_1";
  const OWNER_EMAIL = "pro3dfree2477@gmail.com";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true, owner: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_cg_1").set({
      userId: ALICE_UID,
      title: "Match Win Payout",
      currency: "COINS",
      amount: 2000,
      category: "MATCH_WIN",
      createdAt: now,
    })
  );

  // Regular player cannot run global collectionGroup audit read
  await assertFails(aliceDb.collectionGroup("transactions").get());

  // Verified Owner can audit global transactions ledger
  await assertSucceeds(ownerDb.collectionGroup("transactions").get());
});

test("Custom rooms: public/private, lock & kick rejection, host controls, room chat & Owner close", async () => {
  const OWNER_UID = "owner_uid_1";
  const OWNER_EMAIL = "pro3dfree2477@gmail.com";
  const CHARLIE_UID = "charlie_uid_3";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true, owner: true }).firestore();
  const now = new Date(Date.now() - 3000);

  const customRoom = {
    ...validMatchRoom(ALICE_UID, now),
    roomName: "Lahore Private Cup",
    visibility: "PRIVATE",
    hasPassword: true,
    passwordSalt: "0123456789abcdef0123456789abcdef",
    passwordHash: "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
    ruleVariant: "FAST_SPAWN",
    locked: false,
    playerCodes: ["PK-849210"],
    playerLevels: [3],
    readyUids: [ALICE_UID],
    kickedUids: [],
    closeReason: "",
    diceHistory: [],
  };

  await assertSucceeds(aliceDb.collection("match_rooms").doc("custom_1").set(customRoom));

  // Bob joins waiting room
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("custom_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Zainab Khan", "Bilal"],
      playerAvatars: [0, 1],
      playerCodes: ["PK-849210", "PK-112233"],
      playerLevels: [3, 5],
      readyUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 2500),
    })
  );

  // Room chat: Alice (member) & Bob (member) can read and send; Charlie (non-member) blocked; updates/deletes blocked
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("custom_1").collection("messages").doc("m_1").set({
      roomId: "custom_1",
      senderUid: ALICE_UID,
      senderName: "Zainab Khan",
      senderAvatarIndex: 0,
      senderPlayerCode: "PK-849210",
      text: "Welcome to Lahore Cup!",
      messageType: "TEXT",
      createdAt: new Date(Date.now() - 2400),
    })
  );
  await assertSucceeds(bobDb.collection("match_rooms").doc("custom_1").collection("messages").get());
  await assertFails(charlieDb.collection("match_rooms").doc("custom_1").collection("messages").get());
  await assertFails(
    charlieDb.collection("match_rooms").doc("custom_1").collection("messages").doc("m_2").set({
      roomId: "custom_1",
      senderUid: CHARLIE_UID,
      senderName: "Intruder",
      senderAvatarIndex: 0,
      senderPlayerCode: "PK-000001",
      text: "Spam",
      messageType: "TEXT",
      createdAt: new Date(Date.now() - 2300),
    })
  );
  await assertFails(
    aliceDb.collection("match_rooms").doc("custom_1").collection("messages").doc("m_1").update({ text: "Edited" })
  );

  // Host (Alice) locks the room and kicks Bob; Bob is now blocked from rejoining; Charlie blocked by lock
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("custom_1").update({
      locked: true,
      kickedUids: [BOB_UID],
      memberUids: [ALICE_UID],
      playerNames: ["Zainab Khan"],
      playerAvatars: [0],
      playerCodes: ["PK-849210"],
      playerLevels: [3],
      readyUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  await assertFails(
    bobDb.collection("match_rooms").doc("custom_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      playerNames: ["Zainab Khan", "Bilal"],
      playerAvatars: [0, 1],
      playerCodes: ["PK-849210", "PK-112233"],
      playerLevels: [3, 5],
      updatedAt: new Date(Date.now() - 1800),
    })
  );
  await assertFails(
    charlieDb.collection("match_rooms").doc("custom_1").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      playerNames: ["Zainab Khan", "Charlie"],
      playerAvatars: [0, 2],
      playerCodes: ["PK-849210", "PK-334455"],
      playerLevels: [3, 2],
      updatedAt: new Date(Date.now() - 1700),
    })
  );

  // Room & Chat report + ROOM_ERROR security alert creation succeeds
  await assertSucceeds(
    bobDb.collection("player_reports").doc("rep_chat_1").set({
      reporterUid: BOB_UID,
      reporterName: "Bilal",
      targetUid: "",
      targetPlayerCode: "PK-849210",
      category: "CHAT",
      description: "Chat abuse inside room PK4829",
      status: "OPEN",
      adminNote: "",
      resolvedByUid: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("security_alerts").doc("alert_room_1").set({
      actorUid: BOB_UID,
      route: "room_join",
      reason: "Invalid room password attempt",
      category: "ROOM_ERROR",
      createdAt: now,
    })
  );

  // Verified Owner emergency room close succeeds and locks room permanently in CLOSED state
  await assertSucceeds(
    ownerDb.collection("match_rooms").doc("custom_1").update({
      status: "CLOSED",
      closeReason: "Closed by Owner moderation",
      locked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("match_rooms").doc("custom_1").update({
      locked: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

function validVoiceRoom(ownerUid, now, overrides = {}) {
  const emptySeats = new Array(8).fill("");
  emptySeats[0] = ownerUid;
  const seatNames = new Array(8).fill("");
  seatNames[0] = "Zainab Khan";
  const seatAvatars = new Array(8).fill(0);
  const seatLevels = new Array(8).fill(1);
  seatLevels[0] = 5;
  const seatCodes = new Array(8).fill("");
  seatCodes[0] = "PK-849210";
  return {
    roomCode: "VP4821",
    roomName: "Lahore Mehfil & Ludo",
    announcement: "خوش آمدید! مہذب گفتگو کریں",
    welcomeMessage: "Welcome to Lahore Mehfil! Grab a mic seat.",
    category: "POPULAR",
    ownerUid,
    ownerName: "Zainab Khan",
    ownerAvatarIndex: 0,
    ownerPlayerCode: "PK-849210",
    ownerLevel: 5,
    visibility: "PUBLIC",
    hasPassword: false,
    passwordSalt: "",
    passwordHash: "",
    status: "LIVE",
    seatCount: 8,
    seatUids: emptySeats,
    seatNames,
    seatAvatars,
    seatLevels,
    seatCodes,
    seatMutedSelf: new Array(8).fill(false),
    seatMutedByOwner: new Array(8).fill(false),
    seatLocked: new Array(8).fill(false),
    memberUids: [ownerUid],
    kickedUids: [],
    activeSpeakerCount: 1,
    totalGiftsValue: 0,
    closeReason: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("AGPS voice_rooms: create, join seat, Urdu/English chat, gifts claim, room owner & Super Owner controls", async () => {
  const OWNER_UID = "owner_uid_1";
  const OWNER_EMAIL = "pro3dfree2477@gmail.com";
  const CHARLIE_UID = "charlie_uid_3";
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true, owner: true }).firestore();
  const now = new Date(Date.now() - 4000);

  await assertFails(unauthDb.collection("voice_rooms").where("status", "==", "LIVE").get());
  await assertSucceeds(aliceDb.collection("voice_rooms").doc("vroom_1").set(validVoiceRoom(ALICE_UID, now)));
  await assertSucceeds(bobDb.collection("voice_rooms").where("status", "==", "LIVE").get());
  await assertFails(bobDb.collection("voice_rooms").get());

  // Bob joins room & takes seat #1
  const seatsWithBob = new Array(8).fill("");
  seatsWithBob[0] = ALICE_UID;
  seatsWithBob[1] = BOB_UID;
  const namesWithBob = new Array(8).fill("");
  namesWithBob[0] = "Zainab Khan";
  namesWithBob[1] = "Bilal";
  const codesWithBob = new Array(8).fill("");
  codesWithBob[0] = "PK-849210";
  codesWithBob[1] = "PK-112233";

  await assertSucceeds(
    bobDb.collection("voice_rooms").doc("vroom_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatUids: seatsWithBob,
      seatNames: namesWithBob,
      seatCodes: codesWithBob,
      activeSpeakerCount: 2,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Bob sends Urdu/English chat & emoji; non-member Charlie blocked
  await assertSucceeds(
    bobDb.collection("voice_rooms").doc("vroom_1").collection("messages").doc("msg_1").set({
      roomId: "vroom_1",
      senderUid: BOB_UID,
      senderName: "Bilal",
      senderAvatarIndex: 1,
      senderPlayerCode: "PK-112233",
      text: "السلام علیکم دوستو! Great room 👑",
      messageType: "TEXT",
      giftId: "",
      giftAmount: 0,
      createdAt: new Date(Date.now() - 2500),
    })
  );
  await assertFails(charlieDb.collection("voice_rooms").doc("vroom_1").collection("messages").get());

  // Bob sends gift to Alice -> increments totalGiftsValue & logs unclaimed gift; only Alice (recipient) can claim
  await assertSucceeds(
    bobDb.collection("voice_rooms").doc("vroom_1").collection("gifts").doc("gift_1").set({
      roomId: "vroom_1",
      senderUid: BOB_UID,
      senderName: "Bilal",
      senderPlayerCode: "PK-112233",
      recipientUid: ALICE_UID,
      recipientName: "Zainab Khan",
      giftId: "rose",
      giftName: "Royal Rose",
      currency: "COINS",
      costAmount: 100,
      receiverReward: 80,
      claimed: false,
      createdAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("voice_rooms").doc("vroom_1").update({
      totalGiftsValue: 100,
      updatedAt: new Date(Date.now() - 1900),
    })
  );
  await assertFails(bobDb.collection("voice_rooms").doc("vroom_1").collection("gifts").doc("gift_1").update({ claimed: true }));
  await assertSucceeds(aliceDb.collection("voice_rooms").doc("vroom_1").collection("gifts").doc("gift_1").update({ claimed: true }));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_gift_recv").set({
      userId: ALICE_UID,
      title: "Voice Gift: Royal Rose",
      currency: "COINS",
      amount: 80,
      category: "VOICE_GIFT_RECEIVED",
      createdAt: new Date(Date.now() - 1800),
    })
  );

  // Room owner Alice locks seat #3, mutes Bob, kicks Charlie, updates announcement
  const mutedByOwner = new Array(8).fill(false);
  mutedByOwner[1] = true;
  const lockedSeats = new Array(8).fill(false);
  lockedSeats[2] = true;
  await assertSucceeds(
    aliceDb.collection("voice_rooms").doc("vroom_1").update({
      announcement: "نیا اعلان: لڈو ٹورنامنٹ ابھی شروع ہوگا",
      seatMutedByOwner: mutedByOwner,
      seatLocked: lockedSeats,
      kickedUids: [CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Non-owner Bob cannot lock seats or change room owner
  await assertFails(
    bobDb.collection("voice_rooms").doc("vroom_1").update({
      ownerUid: BOB_UID,
      updatedAt: new Date(Date.now() - 1400),
    })
  );

  // Kicked Charlie cannot join room
  await assertFails(
    charlieDb.collection("voice_rooms").doc("vroom_1").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1300),
    })
  );

  // Super Owner can read app_config with AGPS settings and close abusive voice room
  await assertSucceeds(
    ownerDb.collection("app_config").doc("rewards").set({
      welcomeCoins: 5000,
      dailyBaseCoins: 500,
      dailyGrandChestCoins: 15000,
      wheelJackpotCoins: 10000,
      matchWinXp: 250,
      maintenanceMode: false,
      serverStatus: "ONLINE",
      agpsEnabled: true,
      agpsMaxSeats: 8,
      agpsGiftsEnabled: true,
      agpsGuestSpeakAllowed: false,
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  await assertSucceeds(
    ownerDb.collection("voice_rooms").doc("vroom_1").update({
      status: "CLOSED",
      closeReason: "Closed by Super Owner moderation",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("voice_rooms").doc("vroom_1").update({
      announcement: "Cannot edit after CLOSED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
