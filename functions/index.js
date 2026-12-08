'use strict';

const crypto = require('crypto');
const admin = require('firebase-admin');
const { initializeApp } = require('firebase-admin/app');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { onCall, HttpsError } = require('firebase-functions/v2/https');
const {
  seatMappingForMaxPlayers,
  legalTokenIndices,
  unflattenBoard,
  activeSeatsSet,
  nextActiveTurnSeat,
  applyAuthoritativeMove
} = require('./ludoEngine');

initializeApp();

const DATABASE_ID = 'ai-studio-android-123ludo-30d0b7ff-fac0-439b-8a35-ea4cc3fa8eef';
const db = getFirestore(DATABASE_ID);
const BOOTSTRAP_OWNER_EMAIL = 'pro3dfree2477@gmail.com';

const DAILY_REWARDS = [
  { day: 1, title: 'Day 1', coins: 500, diamonds: 5 },
  { day: 2, title: 'Day 2', coins: 1000, diamonds: 10 },
  { day: 3, title: 'Day 3', coins: 1500, diamonds: 20 },
  { day: 4, title: 'Day 4', coins: 2500, diamonds: 25 },
  { day: 5, title: 'Day 5', coins: 4000, diamonds: 35 },
  { day: 6, title: 'Day 6', coins: 6000, diamonds: 50 },
  { day: 7, title: 'Royal Chest', coins: 15000, diamonds: 120 }
];

const WHEEL_SLICES = [
  { label: '500 Coins', coins: 500, diamonds: 0 },
  { label: '15 Gems', coins: 0, diamonds: 15 },
  { label: '2,500 Coins', coins: 2500, diamonds: 0 },
  { label: '50 Gems', coins: 0, diamonds: 50 },
  { label: '1,000 Coins', coins: 1000, diamonds: 0 },
  { label: 'Jackpot 10K', coins: 10000, diamonds: 25 },
  { label: '1,500 Coins', coins: 1500, diamonds: 0 },
  { label: '30 Gems', coins: 0, diamonds: 30 }
];

const STORE_CATALOG = {
  coins_5k: { title: '5,000 Gold Coins', costCoins: 0, costDiamonds: 15, rewardCoins: 5000, rewardDiamonds: 0 },
  coins_20k: { title: '20,000 Gold Coins', costCoins: 0, costDiamonds: 50, rewardCoins: 20000, rewardDiamonds: 0 },
  coins_60k: { title: '60,000 Gold Coins', costCoins: 0, costDiamonds: 130, rewardCoins: 60000, rewardDiamonds: 0 },
  gems_25: { title: '25 Royal Diamonds', costCoins: 2500, costDiamonds: 0, rewardCoins: 0, rewardDiamonds: 25 },
  gems_100: { title: '100 Royal Diamonds', costCoins: 9000, costDiamonds: 0, rewardCoins: 0, rewardDiamonds: 100 },
  skin_dice_emerald: { title: 'Emerald Crystal Dice', costCoins: 0, costDiamonds: 40, rewardCoins: 0, rewardDiamonds: 0, skinId: 'emerald_crystal', skinType: 'DICE' },
  skin_dice_ruby: { title: 'Imperial Ruby Dice', costCoins: 0, costDiamonds: 60, rewardCoins: 0, rewardDiamonds: 0, skinId: 'ruby_imperial', skinType: 'DICE' },
  skin_board_obsidian: { title: 'Obsidian Midnight Board', costCoins: 8000, costDiamonds: 0, rewardCoins: 0, rewardDiamonds: 0, skinId: 'obsidian_gold', skinType: 'BOARD' },
  skin_board_jade: { title: 'Lahore Jade Marble', costCoins: 6000, costDiamonds: 0, rewardCoins: 0, rewardDiamonds: 0, skinId: 'lahore_jade', skinType: 'BOARD' },
  skin_frame_vip: { title: 'Sapphire VIP Frame', costCoins: 0, costDiamonds: 35, rewardCoins: 0, rewardDiamonds: 0, skinId: 'sapphire_vip', skinType: 'FRAME' }
};

function requireAuth(request) {
  if (!request.auth || !request.auth.uid) {
    throw new HttpsError('unauthenticated', 'Sign-in is required.');
  }
  return request.auth.uid;
}

async function writeAuditLogEntry(actorUid, actorEmail, action, targetId, details, severity = 'INFO') {
  await db.collection('audit_logs').doc().set({
    actorUid: String(actorUid || 'unknown').slice(0, 128),
    actorEmail: String(actorEmail || '').slice(0, 120),
    action: String(action || 'UNKNOWN').slice(0, 64),
    targetId: String(targetId || '').slice(0, 128),
    details: String(details || '').slice(0, 300),
    severity: ['INFO', 'WARNING', 'CRITICAL'].includes(severity) ? severity : 'INFO',
    createdAt: FieldValue.serverTimestamp()
  });
}

async function requireOwnerAdmin(request, attemptedAction = 'OWNER_ENDPOINT') {
  const uid = requireAuth(request);
  const token = request.auth.token || {};
  const provider = token.firebase && token.firebase.sign_in_provider;
  const email = String(token.email || '').trim().toLowerCase();
  const emailVerified = token.email_verified === true;
  const hasOwnerClaim = token.owner === true;

  if (provider === 'anonymous') {
    await writeAuditLogEntry(uid, email, 'UNAUTHORIZED_OWNER_ATTEMPT', attemptedAction, 'Guest account blocked from owner endpoint.', 'CRITICAL');
    throw new HttpsError('permission-denied', 'Guest accounts cannot access Owner controls.');
  }

  const adminDoc = await db.collection('admins').doc(uid).get();
  const isListedAdmin = adminDoc.exists && adminDoc.data()?.role === 'OWNER';
  const isBootstrapOwner = email === BOOTSTRAP_OWNER_EMAIL && emailVerified;

  if (!hasOwnerClaim && !isListedAdmin && !isBootstrapOwner) {
    await writeAuditLogEntry(uid, email, 'UNAUTHORIZED_OWNER_ATTEMPT', attemptedAction, `Blocked non-owner access to ${attemptedAction}.`, 'CRITICAL');
    throw new HttpsError('permission-denied', 'Owner verification required.');
  }

  return { uid, email: email || BOOTSTRAP_OWNER_EMAIL, hasOwnerClaim };
}

function todayKeyUtc() {
  return new Date().toISOString().slice(0, 10);
}

function writeTxEntry(tx, uid, title, currency, amount, category) {
  const ref = db.collection('users').doc(uid).collection('transactions').doc();
  tx.set(ref, {
    userId: uid,
    title: String(title).slice(0, 80),
    currency,
    amount,
    category,
    createdAt: FieldValue.serverTimestamp()
  });
}

// 0. Owner Verification & Custom Claim Bootstrap
exports.bootstrapOwnerClaimServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'bootstrapOwnerClaimServer');
  if (!owner.hasOwnerClaim) {
    await admin.auth().setCustomUserClaims(owner.uid, { owner: true, role: 'OWNER' });
  }
  const adminRef = db.collection('admins').doc(owner.uid);
  const snap = await adminRef.get();
  if (!snap.exists) {
    await adminRef.set({
      userId: owner.uid,
      email: owner.email,
      role: 'OWNER',
      customClaimVerified: true,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp()
    });
  } else {
    await adminRef.update({
      customClaimVerified: true,
      updatedAt: FieldValue.serverTimestamp()
    });
  }
  await writeAuditLogEntry(owner.uid, owner.email, 'OWNER_VERIFIED', owner.uid, 'Verified Owner custom claim and admin registry.', 'INFO');
  return { ok: true, owner: true, uid: owner.uid, email: owner.email };
});

// 1. Server-Validated Daily Login Reward
exports.claimDailyRewardServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const today = todayKeyUtc();
  const userRef = db.collection('users').doc(uid);
  const lbRef = db.collection('leaderboard').doc(uid);

  const rewardResult = await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (!snap.exists) throw new HttpsError('not-found', 'User profile not found.');
    const user = snap.data();
    if (user.suspended) throw new HttpsError('permission-denied', 'Account is suspended.');
    if (user.lastDailyClaimDayKey === today) {
      throw new HttpsError('failed-precondition', "Today's daily reward was already claimed.");
    }
    const nextDay = (user.dailyStreakDay || 0) >= 7 ? 1 : (user.dailyStreakDay || 0) + 1;
    const reward = DAILY_REWARDS[Math.max(0, Math.min(6, nextDay - 1))];
    const newCoins = (user.coins || 0) + reward.coins;
    const newDiamonds = (user.diamonds || 0) + reward.diamonds;

    tx.update(userRef, {
      coins: newCoins,
      diamonds: newDiamonds,
      dailyStreakDay: nextDay,
      lastDailyClaimDayKey: today,
      updatedAt: FieldValue.serverTimestamp()
    });
    tx.set(lbRef, { coins: newCoins, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    writeTxEntry(tx, uid, `Daily Reward (${reward.title})`, 'COINS', reward.coins, 'DAILY_REWARD');
    writeTxEntry(tx, uid, 'Daily Bonus Gems', 'DIAMONDS', reward.diamonds, 'DAILY_REWARD');
    return reward;
  });

  return {
    message: `Claimed +${rewardResult.coins} Coins & +${rewardResult.diamonds} Diamonds!`,
    day: rewardResult.day
  };
});

// 2. Cryptographically Fair Server Lucky Wheel Spin
exports.spinLuckyWheelServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const useFreeDailySpin = Boolean(request.data && request.data.useFreeDailySpin);
  const today = todayKeyUtc();
  const sliceIndex = crypto.randomInt(0, WHEEL_SLICES.length);
  const slice = WHEEL_SLICES[sliceIndex];
  const costDiamonds = useFreeDailySpin ? 0 : 10;
  const userRef = db.collection('users').doc(uid);
  const lbRef = db.collection('leaderboard').doc(uid);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (!snap.exists) throw new HttpsError('not-found', 'Profile missing.');
    const user = snap.data();
    if (user.suspended) throw new HttpsError('permission-denied', 'Account is suspended.');
    if (useFreeDailySpin && user.lastWheelSpinDayKey === today) {
      throw new HttpsError('failed-precondition', 'Free daily spin already used today.');
    }
    if (!useFreeDailySpin && (user.diamonds || 0) < costDiamonds) {
      throw new HttpsError('failed-precondition', 'Not enough Diamonds (10 needed).');
    }
    const newCoins = (user.coins || 0) + slice.coins;
    const newDiamonds = Math.max(0, (user.diamonds || 0) - costDiamonds + slice.diamonds);

    const updates = {
      coins: newCoins,
      diamonds: newDiamonds,
      updatedAt: FieldValue.serverTimestamp()
    };
    if (useFreeDailySpin) updates.lastWheelSpinDayKey = today;

    tx.update(userRef, updates);
    tx.set(lbRef, { coins: newCoins, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    if (slice.coins > 0) writeTxEntry(tx, uid, `Lucky Wheel (${slice.label})`, 'COINS', slice.coins, 'LUCKY_WHEEL');
    if (slice.diamonds > 0) writeTxEntry(tx, uid, `Lucky Wheel (${slice.label})`, 'DIAMONDS', slice.diamonds, 'LUCKY_WHEEL');
    if (costDiamonds > 0) writeTxEntry(tx, uid, 'Lucky Wheel Extra Spin', 'DIAMONDS', -costDiamonds, 'LUCKY_WHEEL');
  });

  return { sliceIndex, label: slice.label };
});

// 3. Server-Authoritative Store Purchase / Skin Equip
exports.purchaseStoreItemServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const itemId = String((request.data && request.data.itemId) || '');
  const item = STORE_CATALOG[itemId];
  if (!item) throw new HttpsError('invalid-argument', 'Unknown store item ID.');

  const userRef = db.collection('users').doc(uid);
  const lbRef = db.collection('leaderboard').doc(uid);

  const outcome = await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (!snap.exists) throw new HttpsError('not-found', 'Profile missing.');
    const user = snap.data();
    if (user.suspended) throw new HttpsError('permission-denied', 'Account is suspended.');
    const unlocked = Array.isArray(user.unlockedSkins) ? user.unlockedSkins : [];

    if (item.skinId && unlocked.includes(item.skinId)) {
      const equipPatch = { updatedAt: FieldValue.serverTimestamp() };
      if (item.skinType === 'DICE') equipPatch.equippedDiceSkin = item.skinId;
      if (item.skinType === 'BOARD') equipPatch.equippedBoardSkin = item.skinId;
      if (item.skinType === 'FRAME') equipPatch.frameId = item.skinId;
      tx.update(userRef, equipPatch);
      if (item.skinType === 'FRAME') {
        tx.set(lbRef, { frameId: item.skinId, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
      }
      return `Equipped ${item.title}!`;
    }

    if ((user.coins || 0) < item.costCoins) throw new HttpsError('failed-precondition', 'Insufficient Gold Coins.');
    if ((user.diamonds || 0) < item.costDiamonds) throw new HttpsError('failed-precondition', 'Insufficient Diamonds.');

    const newCoins = Math.max(0, (user.coins || 0) - item.costCoins + item.rewardCoins);
    const newDiamonds = Math.max(0, (user.diamonds || 0) - item.costDiamonds + item.rewardDiamonds);
    const newSkins = item.skinId && !unlocked.includes(item.skinId)
      ? [...unlocked, item.skinId].slice(0, 30)
      : unlocked;

    const patch = {
      coins: newCoins,
      diamonds: newDiamonds,
      unlockedSkins: newSkins,
      updatedAt: FieldValue.serverTimestamp()
    };
    if (item.skinType === 'DICE') patch.equippedDiceSkin = item.skinId;
    if (item.skinType === 'BOARD') patch.equippedBoardSkin = item.skinId;
    if (item.skinType === 'FRAME') patch.frameId = item.skinId;

    tx.update(userRef, patch);
    tx.set(lbRef, { coins: newCoins, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    if (item.costCoins > 0) writeTxEntry(tx, uid, `Purchased ${item.title}`, 'COINS', -item.costCoins, 'STORE_PURCHASE');
    if (item.costDiamonds > 0) writeTxEntry(tx, uid, `Purchased ${item.title}`, 'DIAMONDS', -item.costDiamonds, 'STORE_PURCHASE');
    if (item.rewardCoins > 0) writeTxEntry(tx, uid, item.title, 'COINS', item.rewardCoins, 'STORE_PURCHASE');
    if (item.rewardDiamonds > 0) writeTxEntry(tx, uid, item.title, 'DIAMONDS', item.rewardDiamonds, 'STORE_PURCHASE');
    return `Unlocked ${item.title}!`;
  });

  return { message: outcome };
});

// 4. Authoritative Matchmaking & Room Entry Stake Escrow
exports.joinOrAutoMatchServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const maxPlayers = [2, 3, 4].includes(Number(request.data?.maxPlayers)) ? Number(request.data.maxPlayers) : 4;
  const entryStake = Math.max(0, Number(request.data?.entryStake ?? 500));
  const requestedRoomId = request.data?.roomId ? String(request.data.roomId) : null;

  const userSnap = await db.collection('users').doc(uid).get();
  if (!userSnap.exists) throw new HttpsError('not-found', 'User profile missing.');
  const user = userSnap.data();
  if (user.suspended) throw new HttpsError('permission-denied', 'Account is suspended.');

  let targetRef = requestedRoomId ? db.collection('match_rooms').doc(requestedRoomId) : null;
  if (!targetRef) {
    const waitingSnap = await db.collection('match_rooms')
      .where('status', '==', 'WAITING')
      .where('maxPlayers', '==', maxPlayers)
      .where('entryStake', '==', entryStake)
      .limit(15)
      .get();
    for (const doc of waitingSnap.docs) {
      const r = doc.data();
      if (!r.testMatch && (r.memberUids || []).length < r.maxPlayers && !(r.memberUids || []).includes(uid)) {
        targetRef = doc.ref;
        break;
      }
    }
  }

  const resultRoom = await db.runTransaction(async (tx) => {
    const freshUserSnap = await tx.get(userSnap.ref);
    const freshUser = freshUserSnap.data();
    if ((freshUser.coins || 0) < entryStake) {
      throw new HttpsError('failed-precondition', 'Insufficient coins to enter this table.');
    }

    if (targetRef) {
      const roomSnap = await tx.get(targetRef);
      if (roomSnap.exists) {
        const room = roomSnap.data();
        if (!room.testMatch && room.status === 'WAITING' && (room.memberUids || []).length < room.maxPlayers && !room.memberUids.includes(uid)) {
          const newMembers = [...room.memberUids, uid];
          const newNames = [...(room.playerNames || []), (freshUser.displayName || 'Player').slice(0, 30)];
          const newAvatars = [...(room.playerAvatars || []), freshUser.avatarIndex || 0];
          const startsNow = newMembers.length >= room.maxPlayers;
          tx.update(targetRef, {
            memberUids: newMembers,
            playerNames: newNames,
            playerAvatars: newAvatars,
            status: startsNow ? 'PLAYING' : 'WAITING',
            turnStartedAt: FieldValue.serverTimestamp(),
            updatedAt: FieldValue.serverTimestamp()
          });
          if (entryStake > 0) {
            tx.update(freshUserSnap.ref, { coins: freshUser.coins - entryStake, updatedAt: FieldValue.serverTimestamp() });
            writeTxEntry(tx, uid, `Match Entry (${room.roomCode})`, 'COINS', -entryStake, 'MATCH_ENTRY');
          }
          return { roomId: targetRef.id, roomCode: room.roomCode, maxPlayers: room.maxPlayers, entryStake: room.entryStake };
        }
      }
    }

    const newRoomRef = db.collection('match_rooms').doc();
    const roomCode = 'PK' + String(crypto.randomInt(1000, 10000));
    tx.set(newRoomRef, {
      roomCode,
      hostUid: uid,
      status: 'WAITING',
      maxPlayers,
      entryStake,
      memberUids: [uid],
      playerNames: [(freshUser.displayName || 'Player').slice(0, 30)],
      playerAvatars: [freshUser.avatarIndex || 0],
      currentTurnIndex: 0,
      lastDiceValue: 0,
      consecutiveSixes: 0,
      winnerIndex: -1,
      boardTokensFlat: Array(16).fill(-1),
      turnNonce: 0,
      turnDurationSec: 15,
      forfeitedUids: [],
      testMatch: false,
      testDiceEnabled: false,
      forcedDiceValue: 0,
      diceHistory: [],
      turnStartedAt: FieldValue.serverTimestamp(),
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp()
    });
    if (entryStake > 0) {
      tx.update(freshUserSnap.ref, { coins: freshUser.coins - entryStake, updatedAt: FieldValue.serverTimestamp() });
      writeTxEntry(tx, uid, `Match Host Stake (${roomCode})`, 'COINS', -entryStake, 'MATCH_ENTRY');
    }
    return { roomId: newRoomRef.id, roomCode, maxPlayers, entryStake };
  });

  return resultRoom;
});

// 5. Server-Authoritative Dice Roll (Public = CSPRNG; Private Dev Test Room Only = Optional Controlled Test Value)
exports.rollDiceServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const roomId = String((request.data && request.data.roomId) || '');
  if (!roomId) throw new HttpsError('invalid-argument', 'roomId is required.');

  const roomRef = db.collection('match_rooms').doc(roomId);

  return db.runTransaction(async (tx) => {
    const snap = await tx.get(roomRef);
    if (!snap.exists) throw new HttpsError('not-found', 'Match room not found.');
    const room = snap.data();
    if (room.status !== 'PLAYING') throw new HttpsError('failed-precondition', 'Match is not active.');

    const mapping = seatMappingForMaxPlayers(room.maxPlayers || 4);
    const memberIdx = mapping.indexOf(room.currentTurnIndex);
    const activeTurnUid = (room.memberUids || [])[memberIdx];
    if (activeTurnUid !== uid) throw new HttpsError('permission-denied', 'Not your turn.');

    // Strict isolation: public competitive matches ALWAYS use CSPRNG random rolls.
    const canUseTestDice = room.testMatch === true &&
      room.testDiceEnabled === true &&
      Number.isInteger(room.forcedDiceValue) &&
      room.forcedDiceValue >= 1 &&
      room.forcedDiceValue <= 6;

    const diceValue = canUseTestDice ? room.forcedDiceValue : crypto.randomInt(1, 7);
    const nextHistory = [...(Array.isArray(room.diceHistory) ? room.diceHistory : []), diceValue].slice(-30);

    const newSixes = diceValue === 6 ? (room.consecutiveSixes || 0) + 1 : 0;
    const tokens = unflattenBoard(room.boardTokensFlat || []);
    const activeSeats = activeSeatsSet(room);
    const legal = newSixes >= 3 ? [] : legalTokenIndices(tokens[room.currentTurnIndex], diceValue);

    const autoAdvance = newSixes >= 3 || legal.length === 0;
    const nextSeat = autoAdvance
      ? nextActiveTurnSeat(tokens, activeSeats, room.currentTurnIndex)
      : room.currentTurnIndex;

    tx.update(roomRef, {
      lastDiceValue: diceValue,
      diceHistory: nextHistory,
      consecutiveSixes: autoAdvance ? 0 : newSixes,
      currentTurnIndex: nextSeat,
      turnNonce: (room.turnNonce || 0) + 1,
      turnStartedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp()
    });

    if (canUseTestDice) {
      const logRef = db.collection('audit_logs').doc();
      tx.set(logRef, {
        actorUid: uid,
        actorEmail: BOOTSTRAP_OWNER_EMAIL,
        action: 'TEST_MATCH_FORCED_DICE_ROLL',
        targetId: roomId,
        details: `Private test match ${room.roomCode} rolled controlled test value ${diceValue}.`,
        severity: 'INFO',
        createdAt: FieldValue.serverTimestamp()
      });
    }

    return {
      diceValue,
      legalTokenIndices: legal,
      forfeitedThreeSixes: newSixes >= 3,
      autoAdvanced: autoAdvance,
      usedTestDice: canUseTestDice
    };
  });
});

// 6. Server-Authoritative Token Move + Win Payout Validation
exports.submitMoveServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const roomId = String(request.data?.roomId || '');
  const tokenIndex = Number(request.data?.tokenIndex);
  if (!roomId || !Number.isInteger(tokenIndex) || tokenIndex < 0 || tokenIndex > 3) {
    throw new HttpsError('invalid-argument', 'Valid roomId and tokenIndex (0..3) required.');
  }

  const roomRef = db.collection('match_rooms').doc(roomId);
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(roomRef);
    if (!snap.exists) throw new HttpsError('not-found', 'Room not found.');
    const room = snap.data();
    if (room.status !== 'PLAYING') throw new HttpsError('failed-precondition', 'Match is not active.');

    const mapping = seatMappingForMaxPlayers(room.maxPlayers || 4);
    const memberIdx = mapping.indexOf(room.currentTurnIndex);
    if ((room.memberUids || [])[memberIdx] !== uid) {
      throw new HttpsError('permission-denied', 'Not your turn.');
    }

    const dice = Number(room.lastDiceValue || 0);
    let outcome;
    try {
      outcome = applyAuthoritativeMove(room, room.currentTurnIndex, tokenIndex, dice);
    } catch (err) {
      throw new HttpsError('invalid-argument', err.message);
    }

    const isWin = outcome.playerCompletedAll;
    tx.update(roomRef, {
      boardTokensFlat: outcome.nextBoardFlat,
      currentTurnIndex: outcome.nextTurnIndex,
      consecutiveSixes: outcome.nextTurnIndex === room.currentTurnIndex ? (room.consecutiveSixes || 0) : 0,
      status: isWin ? 'FINISHED' : 'PLAYING',
      winnerIndex: isWin ? room.currentTurnIndex : -1,
      turnNonce: (room.turnNonce || 0) + 1,
      turnStartedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp()
    });

    if (isWin && !room.testMatch) {
      const pot = (room.entryStake || 0) * ((room.memberUids || []).length);
      const userRef = db.collection('users').doc(uid);
      const uSnap = await tx.get(userRef);
      if (uSnap.exists) {
        const u = uSnap.data();
        const nextCoins = (u.coins || 0) + pot;
        const nextXp = (u.xp || 0) + 250;
        const nextLevel = Math.min(999, 1 + Math.floor(nextXp / 500));
        const nextWins = (u.wins || 0) + 1;
        tx.update(userRef, {
          coins: nextCoins,
          xp: nextXp,
          level: nextLevel,
          matchesPlayed: (u.matchesPlayed || 0) + 1,
          wins: nextWins,
          winStreak: (u.winStreak || 0) + 1,
          captures: (u.captures || 0) + outcome.capturedCount,
          updatedAt: FieldValue.serverTimestamp()
        });
        tx.set(db.collection('leaderboard').doc(uid), {
          coins: nextCoins,
          wins: nextWins,
          level: nextLevel,
          updatedAt: FieldValue.serverTimestamp()
        }, { merge: true });
        if (pot > 0) writeTxEntry(tx, uid, `Ludo Victory (${room.roomCode})`, 'COINS', pot, 'MATCH_WIN');
      }
    }

    return { ok: true, won: isWin, bonusTurn: outcome.bonusTurn };
  });
});

// 7. Server-Side Friend Request Accept (Atomic Mutual Graph Write)
exports.respondFriendRequestServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const requestId = String(request.data?.requestId || '');
  const accept = Boolean(request.data?.accept);
  if (!requestId) throw new HttpsError('invalid-argument', 'requestId is required.');

  const reqRef = db.collection('friend_requests').doc(requestId);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(reqRef);
    if (!snap.exists) throw new HttpsError('not-found', 'Friend request not found.');
    const fr = snap.data();
    if (fr.toUid !== uid || fr.status !== 'PENDING') {
      throw new HttpsError('permission-denied', 'Cannot respond to this request.');
    }
    const mySnap = await tx.get(db.collection('users').doc(uid));
    const myProfile = mySnap.exists ? mySnap.data() : {};

    tx.update(reqRef, {
      status: accept ? 'ACCEPTED' : 'DECLINED',
      updatedAt: FieldValue.serverTimestamp()
    });

    if (accept) {
      tx.set(db.collection('users').doc(uid).collection('friends').doc(fr.fromUid), {
        userId: uid,
        friendUid: fr.fromUid,
        friendPlayerCode: fr.fromPlayerCode,
        friendName: fr.fromName,
        friendAvatarIndex: fr.fromAvatarIndex || 0,
        friendLevel: fr.fromLevel || 1,
        status: 'ONLINE',
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp()
      });
      tx.set(db.collection('users').doc(fr.fromUid).collection('friends').doc(uid), {
        userId: fr.fromUid,
        friendUid: uid,
        friendPlayerCode: myProfile.playerCode || fr.toPlayerCode,
        friendName: myProfile.displayName || fr.toName,
        friendAvatarIndex: myProfile.avatarIndex || 0,
        friendLevel: myProfile.level || 1,
        status: 'ONLINE',
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp()
      });
    }
  });

  return { ok: true, accepted: accept };
});

// 8. Authoritative Leave / Forfeit Online Match Room
exports.leaveMatchRoomServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const roomId = String(request.data?.roomId || '');
  if (!roomId) throw new HttpsError('invalid-argument', 'roomId is required.');

  const roomRef = db.collection('match_rooms').doc(roomId);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(roomRef);
    if (!snap.exists) return;
    const room = snap.data();
    const members = room.memberUids || [];
    if (!members.includes(uid) || room.status === 'FINISHED') return;

    if (room.status === 'WAITING') {
      const idx = members.indexOf(uid);
      if (members.length <= 1) {
        tx.delete(roomRef);
      } else {
        const nextMembers = members.filter((_, i) => i !== idx);
        const nextNames = (room.playerNames || []).filter((_, i) => i !== idx);
        const nextAvatars = (room.playerAvatars || []).filter((_, i) => i !== idx);
        tx.update(roomRef, {
          memberUids: nextMembers,
          playerNames: nextNames,
          playerAvatars: nextAvatars,
          updatedAt: FieldValue.serverTimestamp()
        });
      }
      return;
    }

    const forfeited = Array.from(new Set([...(room.forfeitedUids || []), uid]));
    const mapping = seatMappingForMaxPlayers(room.maxPlayers || 4);
    const activeNonForfeitedSeats = [];
    for (let i = 0; i < members.length && i < mapping.length; i++) {
      if (!forfeited.includes(members[i])) activeNonForfeitedSeats.push(mapping[i]);
    }
    const tokens = unflattenBoard(room.boardTokensFlat || []);
    const activeSet = new Set(activeNonForfeitedSeats);

    if (activeNonForfeitedSeats.length <= 1) {
      const winnerSeat = activeNonForfeitedSeats.length === 1 ? activeNonForfeitedSeats[0] : -1;
      tx.update(roomRef, {
        forfeitedUids: forfeited,
        status: 'FINISHED',
        winnerIndex: winnerSeat,
        turnNonce: (room.turnNonce || 0) + 1,
        turnStartedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp()
      });
    } else {
      const myMemberIdx = members.indexOf(uid);
      const mySeat = myMemberIdx >= 0 && myMemberIdx < mapping.length ? mapping[myMemberIdx] : -1;
      const nextTurn = room.currentTurnIndex === mySeat
        ? nextActiveTurnSeat(tokens, activeSet, room.currentTurnIndex)
        : room.currentTurnIndex;
      tx.update(roomRef, {
        forfeitedUids: forfeited,
        currentTurnIndex: nextTurn,
        turnNonce: (room.turnNonce || 0) + 1,
        turnStartedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp()
      });
    }
  });
  return { ok: true };
});

// 9. Server-Side Friend Match Invite
exports.inviteFriendToRoomServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const toUid = String(request.data?.toUid || '');
  const roomId = String(request.data?.roomId || '');
  if (!toUid || !roomId || toUid === uid) {
    throw new HttpsError('invalid-argument', 'Valid toUid and roomId required.');
  }

  const [userSnap, roomSnap] = await Promise.all([
    db.collection('users').doc(uid).get(),
    db.collection('match_rooms').doc(roomId).get()
  ]);
  if (!userSnap.exists || !roomSnap.exists) {
    throw new HttpsError('not-found', 'Profile or waiting room not found.');
  }
  const u = userSnap.data();
  const r = roomSnap.data();
  if (r.status !== 'WAITING' || !(r.memberUids || []).includes(uid)) {
    throw new HttpsError('failed-precondition', 'Room must be waiting and belong to sender.');
  }

  const inviteRef = db.collection('match_invites').doc();
  await inviteRef.set({
    fromUid: uid,
    fromName: (u.displayName || 'Player').slice(0, 30),
    fromAvatarIndex: u.avatarIndex || 0,
    toUid,
    roomId,
    roomCode: r.roomCode,
    maxPlayers: r.maxPlayers || 4,
    entryStake: r.entryStake || 500,
    status: 'PENDING',
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  });

  return { inviteId: inviteRef.id };
});

// 10. Player Report Submission
exports.submitPlayerReportServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const targetUid = String(request.data?.targetUid || '').slice(0, 128);
  const targetPlayerCode = String(request.data?.targetPlayerCode || '').slice(0, 16);
  const category = ['CHEATING', 'ABUSE', 'BUG', 'PAYMENT', 'ROOM', 'CHAT', 'OTHER'].includes(request.data?.category)
    ? request.data.category
    : 'OTHER';
  const description = String(request.data?.description || '').trim().slice(0, 300);
  if (!description) throw new HttpsError('invalid-argument', 'Report description is required.');

  const reporterSnap = await db.collection('users').doc(uid).get();
  const reporterName = reporterSnap.exists ? (reporterSnap.data().displayName || 'Player') : 'Player';

  const reportRef = db.collection('player_reports').doc();
  await reportRef.set({
    reporterUid: uid,
    reporterName: String(reporterName).slice(0, 30),
    targetUid,
    targetPlayerCode,
    category,
    description,
    status: 'OPEN',
    adminNote: '',
    resolvedByUid: '',
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  });
  return { reportId: reportRef.id };
});

// 11. OWNER ONLY: Live Dashboard Telemetry
exports.getOwnerDashboardStatsServer = onCall(async (request) => {
  await requireOwnerAdmin(request, 'getOwnerDashboardStatsServer');
  const [usersSnap, lbSnap, roomsSnap, reportsSnap, configSnap] = await Promise.all([
    db.collection('users').get(),
    db.collection('leaderboard').get(),
    db.collection('match_rooms').get(),
    db.collection('player_reports').where('status', '==', 'OPEN').get(),
    db.collection('app_config').doc('rewards').get()
  ]);

  let guestCount = 0;
  let googleCount = 0;
  let emailCount = 0;
  let totalCoins = 0;
  let totalMatchesPlayed = 0;
  let totalWins = 0;
  let newRegistrations24h = 0;
  const dayAgoMs = Date.now() - 24 * 60 * 60 * 1000;

  usersSnap.forEach((doc) => {
    const u = doc.data();
    if (u.accountType === 'GOOGLE') googleCount += 1;
    else if (u.accountType === 'EMAIL') emailCount += 1;
    else guestCount += 1;
    totalCoins += Number(u.coins || 0);
    totalMatchesPlayed += Number(u.matchesPlayed || 0);
    totalWins += Number(u.wins || 0);
    if (u.createdAt && u.createdAt.toMillis() >= dayAgoMs) newRegistrations24h += 1;
  });

  let onlinePlayers = 0;
  lbSnap.forEach((doc) => {
    const s = doc.data().status;
    if (s === 'ONLINE' || s === 'IN_GAME') onlinePlayers += 1;
  });

  let activeGames = 0;
  let totalActiveRooms = 0;
  let publicRooms = 0;
  let privateRooms = 0;
  let totalPlayersInRooms = 0;
  let roomsCreated24h = 0;
  roomsSnap.forEach((doc) => {
    const r = doc.data();
    if (r.status === 'PLAYING') activeGames += 1;
    if (r.status === 'WAITING' || r.status === 'PLAYING') {
      totalActiveRooms += 1;
      if (r.visibility === 'PRIVATE') privateRooms += 1;
      else publicRooms += 1;
      totalPlayersInRooms += Array.isArray(r.memberUids) ? r.memberUids.length : 0;
    }
    if (r.createdAt && r.createdAt.toMillis() >= dayAgoMs) roomsCreated24h += 1;
  });

  return {
    totalPlayers: usersSnap.size,
    onlinePlayers,
    activeGames,
    totalActiveRooms,
    publicRooms,
    privateRooms,
    totalPlayersInRooms,
    roomsCreated24h,
    guestAccounts: guestCount,
    googleAccounts: googleCount,
    emailAccounts: emailCount,
    totalCoinsInCirculation: totalCoins,
    newRegistrations24h,
    totalMatchesPlayed,
    totalWins,
    openReports: reportsSnap.size,
    serverStatus: configSnap.exists ? (configSnap.data().serverStatus || 'ONLINE') : 'ONLINE'
  };
});

// 12. OWNER ONLY: Configure Private Dev/Test Match Dice (Never alters public rooms)
exports.configureTestDiceServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'configureTestDiceServer');
  const enabled = Boolean(request.data?.enabled);
  const forcedValue = Number(request.data?.forcedValue || 0);
  const targetRoomId = String(request.data?.targetRoomId || '').trim().slice(0, 128);
  const testAnimationSkin = String(request.data?.testAnimationSkin || 'ivory_gold').slice(0, 32);

  if (!Number.isInteger(forcedValue) || forcedValue < 0 || forcedValue > 6) {
    throw new HttpsError('invalid-argument', 'forcedValue must be 0..6.');
  }

  if (targetRoomId) {
    const roomRef = db.collection('match_rooms').doc(targetRoomId);
    const roomSnap = await roomRef.get();
    if (!roomSnap.exists) throw new HttpsError('not-found', 'Target test room not found.');
    const room = roomSnap.data();
    if (room.testMatch !== true) {
      await writeAuditLogEntry(
        owner.uid,
        owner.email,
        'BLOCKED_PUBLIC_DICE_CONTROL',
        targetRoomId,
        'Blocked attempt to attach test dice controller to a public competitive match.',
        'CRITICAL'
      );
      throw new HttpsError('failed-precondition', 'Dice control is strictly restricted to private dev test matches.');
    }
    await roomRef.update({
      testDiceEnabled: enabled,
      forcedDiceValue: enabled ? forcedValue : 0,
      updatedAt: FieldValue.serverTimestamp()
    });
  }

  await db.collection('dice_control_config').doc('global_dev').set({
    enabled,
    forcedValue: enabled ? forcedValue : 0,
    targetRoomId,
    testAnimationSkin,
    updatedByUid: owner.uid,
    updatedAt: FieldValue.serverTimestamp()
  });

  await writeAuditLogEntry(
    owner.uid,
    owner.email,
    'TEST_DICE_CONFIG_UPDATED',
    targetRoomId || 'global_dev',
    `Test dice enabled=${enabled}, forcedValue=${forcedValue}, skin=${testAnimationSkin}`,
    'INFO'
  );
  return { ok: true, enabled, forcedValue, targetRoomId };
});

// 13. OWNER ONLY: Reset Test Dice Configuration
exports.resetTestDiceServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'resetTestDiceServer');
  const targetRoomId = String(request.data?.targetRoomId || '').trim().slice(0, 128);
  await db.collection('dice_control_config').doc('global_dev').set({
    enabled: false,
    forcedValue: 0,
    targetRoomId: '',
    testAnimationSkin: 'ivory_gold',
    updatedByUid: owner.uid,
    updatedAt: FieldValue.serverTimestamp()
  });
  if (targetRoomId) {
    const roomRef = db.collection('match_rooms').doc(targetRoomId);
    const snap = await roomRef.get();
    if (snap.exists && snap.data().testMatch === true) {
      await roomRef.update({
        testDiceEnabled: false,
        forcedDiceValue: 0,
        updatedAt: FieldValue.serverTimestamp()
      });
    }
  }
  await writeAuditLogEntry(owner.uid, owner.email, 'TEST_DICE_RESET', targetRoomId || 'global_dev', 'Reset all test dice controls to random.', 'INFO');
  return { ok: true };
});

// 14. OWNER ONLY: Suspend or Unsuspend Player Account
exports.suspendPlayerServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'suspendPlayerServer');
  const targetUid = String(request.data?.targetUid || '').trim();
  const suspended = Boolean(request.data?.suspended);
  const reason = String(request.data?.reason || (suspended ? 'Policy violation' : '')).trim().slice(0, 160);
  if (!targetUid) throw new HttpsError('invalid-argument', 'targetUid is required.');
  if (targetUid === owner.uid) throw new HttpsError('failed-precondition', 'Owner cannot suspend own account.');

  const userRef = db.collection('users').doc(targetUid);
  const snap = await userRef.get();
  if (!snap.exists) throw new HttpsError('not-found', 'Target player not found.');

  await userRef.update({
    suspended,
    suspensionReason: suspended ? reason : '',
    updatedAt: FieldValue.serverTimestamp()
  });
  await writeAuditLogEntry(
    owner.uid,
    owner.email,
    suspended ? 'PLAYER_SUSPENDED' : 'PLAYER_UNSUSPENDED',
    targetUid,
    suspended ? `Suspended ${targetUid}: ${reason}` : `Restored account ${targetUid}.`,
    suspended ? 'WARNING' : 'INFO'
  );
  return { ok: true, suspended };
});

// 15. OWNER ONLY: Issue Validated Promotional Coins or Diamonds
exports.grantPlayerCoinsServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'grantPlayerCoinsServer');
  const targetUid = String(request.data?.targetUid || '').trim();
  const currency = request.data?.currency === 'DIAMONDS' ? 'DIAMONDS' : 'COINS';
  const amount = Number(request.data?.amount || 0);
  const reason = String(request.data?.reason || 'Owner Promotional Grant').trim().slice(0, 80);

  if (!targetUid || !Number.isInteger(amount) || amount <= 0 || amount > 1000000) {
    throw new HttpsError('invalid-argument', 'Valid targetUid and integer amount (1..1,000,000) required.');
  }

  const userRef = db.collection('users').doc(targetUid);
  const lbRef = db.collection('leaderboard').doc(targetUid);

  const nextBalance = await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    if (!snap.exists) throw new HttpsError('not-found', 'Player account not found.');
    const u = snap.data();
    const updatedCoins = currency === 'COINS' ? (u.coins || 0) + amount : (u.coins || 0);
    const updatedDiamonds = currency === 'DIAMONDS' ? (u.diamonds || 0) + amount : (u.diamonds || 0);

    tx.update(userRef, {
      coins: updatedCoins,
      diamonds: updatedDiamonds,
      updatedAt: FieldValue.serverTimestamp()
    });
    if (currency === 'COINS') {
      tx.set(lbRef, { coins: updatedCoins, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    }
    writeTxEntry(tx, targetUid, reason, currency, amount, 'ADMIN_REWARD');
    tx.set(db.collection('users').doc(targetUid).collection('notifications').doc(), {
      userId: targetUid,
      title: 'Royal Gift Credited!',
      body: `You received +${amount} ${currency === 'COINS' ? 'Gold Coins' : 'Diamonds'}: ${reason}`.slice(0, 200),
      type: 'REWARD',
      unread: true,
      createdAt: FieldValue.serverTimestamp()
    });
    return { coins: updatedCoins, diamonds: updatedDiamonds };
  });

  await writeAuditLogEntry(
    owner.uid,
    owner.email,
    'ADMIN_COIN_GRANT',
    targetUid,
    `Granted +${amount} ${currency} (${reason})`,
    'INFO'
  );
  return { ok: true, ...nextBalance };
});

// 16. OWNER ONLY: Resolve Player Report
exports.resolveReportServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'resolveReportServer');
  const reportId = String(request.data?.reportId || '').trim();
  const status = ['OPEN', 'REVIEWED', 'RESOLVED', 'DISMISSED'].includes(request.data?.status)
    ? request.data.status
    : 'RESOLVED';
  const adminNote = String(request.data?.adminNote || '').trim().slice(0, 200);
  if (!reportId) throw new HttpsError('invalid-argument', 'reportId required.');

  const reportRef = db.collection('player_reports').doc(reportId);
  await reportRef.update({
    status,
    adminNote,
    resolvedByUid: owner.uid,
    updatedAt: FieldValue.serverTimestamp()
  });
  await writeAuditLogEntry(owner.uid, owner.email, 'REPORT_STATUS_UPDATED', reportId, `Report -> ${status}: ${adminNote}`, 'INFO');
  return { ok: true, status };
});

// 17. OWNER ONLY: Manage Live Events, Tournaments, Rewards Config & Announcements
exports.saveAdminEventServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'saveAdminEventServer');
  const eventId = String(request.data?.eventId || db.collection('game_events').doc().id).trim();
  const ref = db.collection('game_events').doc(eventId);
  const existing = await ref.get();

  await ref.set({
    title: String(request.data?.title || 'Pakistan Royal Event').trim().slice(0, 60),
    subtitle: String(request.data?.subtitle || 'Play Ludo matches to earn bonus rewards').trim().slice(0, 140),
    badge: String(request.data?.badge || 'LIVE EVENT').trim().slice(0, 24),
    eventType: request.data?.eventType === 'TOURNAMENT' ? 'TOURNAMENT' : 'EVENT',
    entryStake: Math.max(0, Math.min(1000000, Number(request.data?.entryStake || 0))),
    rewardCoins: Math.max(0, Number(request.data?.rewardCoins || 0)),
    rewardDiamonds: Math.max(0, Number(request.data?.rewardDiamonds || 0)),
    targetWins: Math.max(1, Math.min(1000, Number(request.data?.targetWins || 3))),
    metricType: request.data?.metricType === 'CAPTURES' ? 'CAPTURES' : 'WINS',
    startDateLabel: String(request.data?.startDateLabel || '').trim().slice(0, 24),
    endDateLabel: String(request.data?.endDateLabel || '').trim().slice(0, 24),
    participantCount: Math.max(0, Number(request.data?.participantCount ?? (existing.exists ? (existing.data().participantCount || 0) : 0))),
    active: request.data?.active !== false,
    updatedByUid: owner.uid,
    createdAt: existing.exists ? existing.data().createdAt : FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  });
  await writeAuditLogEntry(owner.uid, owner.email, 'EVENT_SAVED', eventId, `Saved ${request.data?.eventType || 'EVENT'} ${request.data?.title || eventId}`, 'INFO');
  return { ok: true, eventId };
});

exports.saveRewardConfigServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'saveRewardConfigServer');
  const supportedModes = Array.isArray(request.data?.supportedModes)
    ? request.data.supportedModes.map((m) => String(m).slice(0, 24)).slice(0, 10)
    : ['ONLINE_2P', 'ONLINE_4P', 'VS_BOT', 'LOCAL_PASS'];
  const payload = {
    welcomeCoins: Math.max(0, Math.min(1000000, Number(request.data?.welcomeCoins ?? 5000))),
    dailyBaseCoins: Math.max(0, Math.min(1000000, Number(request.data?.dailyBaseCoins ?? 500))),
    dailyGrandChestCoins: Math.max(0, Math.min(1000000, Number(request.data?.dailyGrandChestCoins ?? 15000))),
    wheelJackpotCoins: Math.max(0, Math.min(1000000, Number(request.data?.wheelJackpotCoins ?? 10000))),
    matchWinXp: Math.max(0, Math.min(50000, Number(request.data?.matchWinXp ?? 250))),
    matchWinBonusCoins: Math.max(0, Math.min(500000, Number(request.data?.matchWinBonusCoins ?? 250))),
    referralRewardCoins: Math.max(0, Math.min(500000, Number(request.data?.referralRewardCoins ?? 1000))),
    supportedModes,
    notificationsEnabled: request.data?.notificationsEnabled !== false,
    maintenanceMode: Boolean(request.data?.maintenanceMode),
    serverStatus: ['ONLINE', 'DEGRADED', 'MAINTENANCE'].includes(request.data?.serverStatus)
      ? request.data.serverStatus
      : 'ONLINE',
    updatedByUid: owner.uid,
    updatedAt: FieldValue.serverTimestamp()
  };
  await db.collection('app_config').doc('rewards').set(payload);
  await writeAuditLogEntry(owner.uid, owner.email, 'REWARD_CONFIG_UPDATED', 'rewards', `Status=${payload.serverStatus}, DailyBase=${payload.dailyBaseCoins}, Maint=${payload.maintenanceMode}`, 'INFO');
  return { ok: true };
});

exports.publishAnnouncementServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'publishAnnouncementServer');
  const announcementId = String(request.data?.announcementId || db.collection('announcements').doc().id).trim();
  const ref = db.collection('announcements').doc(announcementId);
  const existing = await ref.get();
  await ref.set({
    title: String(request.data?.title || '123 Ludo Update').trim().slice(0, 60),
    message: String(request.data?.message || '').trim().slice(0, 220),
    priority: ['INFO', 'EVENT', 'MAINTENANCE'].includes(request.data?.priority) ? request.data.priority : 'INFO',
    active: request.data?.active !== false,
    createdByUid: owner.uid,
    createdAt: existing.exists ? existing.data().createdAt : FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  });
  await writeAuditLogEntry(owner.uid, owner.email, 'ANNOUNCEMENT_PUBLISHED', announcementId, `Published: ${request.data?.title || announcementId}`, 'INFO');
  return { ok: true, announcementId };
});

// 18. Custom Multiplayer Room System (Server-Authoritative Rate Limits, Salted Password Hash & Host Controls)
function hashRoomPassword(password, salt) {
  return crypto.createHash('sha256').update(`${salt}:${password}`).digest('hex');
}

function sanitizeRoomName(name) {
  const clean = String(name || 'Royal Room').trim().replace(/\s+/g, ' ').slice(0, 40);
  return clean || 'Royal Room';
}

function sanitizeRuleVariant(v) {
  return ['CLASSIC', 'FAST_SPAWN', 'NO_MERCY'].includes(v) ? v : 'CLASSIC';
}

function safeDurationSec(sec) {
  const n = Number(sec);
  return [10, 15, 20, 30].includes(n) ? n : 15;
}

exports.createCustomRoomServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const roomName = sanitizeRoomName(request.data?.roomName);
  const maxPlayers = [2, 3, 4].includes(Number(request.data?.maxPlayers)) ? Number(request.data.maxPlayers) : 4;
  const entryStake = Math.max(0, Number(request.data?.entryStake ?? 500));
  const visibility = request.data?.visibility === 'PRIVATE' ? 'PRIVATE' : 'PUBLIC';
  const rawPassword = String(request.data?.password || '').trim();
  const ruleVariant = sanitizeRuleVariant(request.data?.ruleVariant);
  const turnDurationSec = safeDurationSec(request.data?.turnDurationSec);

  if (rawPassword && (rawPassword.length < 4 || rawPassword.length > 24)) {
    throw new HttpsError('invalid-argument', 'Room password must be 4 to 24 characters.');
  }

  const userSnap = await db.collection('users').doc(uid).get();
  if (!userSnap.exists) throw new HttpsError('not-found', 'User profile not found.');
  const user = userSnap.data();
  if (user.suspended) throw new HttpsError('permission-denied', 'Suspended accounts cannot create rooms.');
  if ((user.coins || 0) < entryStake) throw new HttpsError('failed-precondition', 'Insufficient coins for entry stake.');

  // Rate limiting: max 3 active hosted rooms + max 5 created in last 10 mins
  const recentSnap = await db.collection('match_rooms').where('hostUid', '==', uid).limit(20).get();
  const tenMinsAgo = Date.now() - 10 * 60 * 1000;
  let openHosted = 0;
  let recentCreated = 0;
  recentSnap.forEach((doc) => {
    const r = doc.data();
    if (r.status === 'WAITING' || r.status === 'PLAYING') openHosted += 1;
    if (r.createdAt && r.createdAt.toMillis() >= tenMinsAgo) recentCreated += 1;
  });
  if (openHosted >= 3) {
    throw new HttpsError('resource-exhausted', 'Close an existing active room before hosting another (max 3).');
  }
  if (recentCreated >= 5) {
    throw new HttpsError('resource-exhausted', 'Too many rooms created recently. Please wait a few minutes.');
  }

  const roomCode = 'PK' + String(crypto.randomInt(1000, 10000));
  const hasPassword = rawPassword.length >= 4;
  const passwordSalt = hasPassword ? crypto.randomBytes(16).toString('hex') : '';
  const passwordHash = hasPassword ? hashRoomPassword(rawPassword, passwordSalt) : '';
  const roomRef = db.collection('match_rooms').doc();

  await roomRef.set({
    roomCode,
    roomName,
    hostUid: uid,
    status: 'WAITING',
    visibility,
    hasPassword,
    passwordSalt,
    passwordHash,
    ruleVariant,
    locked: false,
    maxPlayers,
    entryStake,
    memberUids: [uid],
    playerNames: [(user.displayName || 'Player').slice(0, 30)],
    playerAvatars: [user.avatarIndex || 0],
    playerCodes: [user.playerCode || 'PK-100000'],
    playerLevels: [user.level || 1],
    readyUids: [uid],
    kickedUids: [],
    closeReason: '',
    currentTurnIndex: 0,
    lastDiceValue: 0,
    consecutiveSixes: 0,
    winnerIndex: -1,
    boardTokensFlat: Array(16).fill(-1),
    turnNonce: 0,
    turnDurationSec,
    forfeitedUids: [],
    testMatch: false,
    testDiceEnabled: false,
    forcedDiceValue: 0,
    diceHistory: [],
    turnStartedAt: FieldValue.serverTimestamp(),
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  });

  return { roomId: roomRef.id, roomCode, visibility, hasPassword };
});

exports.joinRoomByCodeServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const roomCode = String(request.data?.roomCode || '').trim().toUpperCase();
  const passwordInput = String(request.data?.password || '').trim();
  if (roomCode.length < 4) throw new HttpsError('invalid-argument', 'Valid room code required.');

  const [userSnap, roomQuery] = await Promise.all([
    db.collection('users').doc(uid).get(),
    db.collection('match_rooms').where('roomCode', '==', roomCode).limit(5).get()
  ]);
  if (!userSnap.exists) throw new HttpsError('not-found', 'User profile not found.');
  const user = userSnap.data();
  if (user.suspended) throw new HttpsError('permission-denied', 'Account is suspended.');

  const candidates = roomQuery.docs.filter((d) => !['FINISHED', 'CLOSED'].includes(d.data().status));
  if (candidates.length === 0) throw new HttpsError('not-found', `Room ${roomCode} not found or closed.`);
  const targetRef = candidates[0].ref;

  // Prevent duplicate active sessions in another room
  const myActiveSnap = await db.collection('match_rooms').where('memberUids', 'array-contains', uid).limit(10).get();
  const conflict = myActiveSnap.docs.find((d) => {
    const r = d.data();
    return d.id !== targetRef.id && ['WAITING', 'PLAYING'].includes(r.status) && !(r.forfeitedUids || []).includes(uid);
  });
  if (conflict) {
    throw new HttpsError('failed-precondition', `Leave your active room (${conflict.data().roomCode}) before joining another.`);
  }

  return db.runTransaction(async (tx) => {
    const snap = await tx.get(targetRef);
    const room = snap.data();
    const members = room.memberUids || [];
    if (members.includes(uid)) {
      return { roomId: targetRef.id, roomCode: room.roomCode, reconnected: true };
    }
    if (room.status !== 'WAITING') throw new HttpsError('failed-precondition', 'Match already started.');
    if (room.locked) throw new HttpsError('failed-precondition', 'Room is currently locked by Host.');
    if ((room.kickedUids || []).includes(uid)) throw new HttpsError('permission-denied', 'You were removed from this room by the Host.');
    if (members.length >= (room.maxPlayers || 4)) throw new HttpsError('resource-exhausted', 'Room is already full.');
    if ((user.coins || 0) < (room.entryStake || 0)) throw new HttpsError('failed-precondition', 'Insufficient coins for room stake.');

    if (room.hasPassword) {
      if (!passwordInput) throw new HttpsError('permission-denied', 'Room password is required.');
      const candidateHash = hashRoomPassword(passwordInput, room.passwordSalt || '');
      if (candidateHash !== room.passwordHash) {
        throw new HttpsError('permission-denied', 'Incorrect room password.');
      }
    }

    tx.update(targetRef, {
      memberUids: [...members, uid],
      playerNames: [...(room.playerNames || []), (user.displayName || 'Player').slice(0, 30)],
      playerAvatars: [...(room.playerAvatars || []), user.avatarIndex || 0],
      playerCodes: [...(room.playerCodes || []), user.playerCode || 'PK-100000'],
      playerLevels: [...(room.playerLevels || []), user.level || 1],
      updatedAt: FieldValue.serverTimestamp()
    });
    return { roomId: targetRef.id, roomCode: room.roomCode, reconnected: false };
  });
});

exports.updateRoomLobbyServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const roomId = String(request.data?.roomId || '').trim();
  const action = String(request.data?.action || '').trim().toUpperCase();
  if (!roomId || !action) throw new HttpsError('invalid-argument', 'roomId and action required.');

  const roomRef = db.collection('match_rooms').doc(roomId);
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(roomRef);
    if (!snap.exists) throw new HttpsError('not-found', 'Room not found.');
    const room = snap.data();
    const members = room.memberUids || [];
    if (!members.includes(uid)) throw new HttpsError('permission-denied', 'Not a room member.');
    if (room.status !== 'WAITING') throw new HttpsError('failed-precondition', 'Room is no longer in lobby.');

    if (action === 'TOGGLE_READY') {
      const ready = new Set(room.readyUids || []);
      if (ready.has(uid)) ready.delete(uid);
      else ready.add(uid);
      tx.update(roomRef, { readyUids: Array.from(ready), updatedAt: FieldValue.serverTimestamp() });
      return { ok: true };
    }

    if (room.hostUid !== uid) throw new HttpsError('permission-denied', 'Only Room Host can perform this action.');

    if (action === 'LOCK') {
      tx.update(roomRef, { locked: Boolean(request.data?.locked), updatedAt: FieldValue.serverTimestamp() });
    } else if (action === 'UPDATE_SETTINGS') {
      const maxPlayers = [2, 3, 4].includes(Number(request.data?.maxPlayers)) ? Number(request.data.maxPlayers) : room.maxPlayers;
      if (maxPlayers < members.length) throw new HttpsError('failed-precondition', 'Cannot shrink capacity below current player count.');
      const entryStake = Math.max(0, Number(request.data?.entryStake ?? room.entryStake));
      const roomName = sanitizeRoomName(request.data?.roomName ?? room.roomName);
      const ruleVariant = sanitizeRuleVariant(request.data?.ruleVariant ?? room.ruleVariant);
      const turnDurationSec = safeDurationSec(request.data?.turnDurationSec ?? room.turnDurationSec);
      tx.update(roomRef, { roomName, maxPlayers, entryStake, ruleVariant, turnDurationSec, updatedAt: FieldValue.serverTimestamp() });
    } else if (action === 'KICK') {
      const targetUid = String(request.data?.targetUid || '').trim();
      if (!targetUid || targetUid === uid) throw new HttpsError('invalid-argument', 'Cannot kick host.');
      const idx = members.indexOf(targetUid);
      if (idx >= 0) {
        tx.update(roomRef, {
          memberUids: members.filter((_, i) => i !== idx),
          playerNames: (room.playerNames || []).filter((_, i) => i !== idx),
          playerAvatars: (room.playerAvatars || []).filter((_, i) => i !== idx),
          playerCodes: (room.playerCodes || []).filter((_, i) => i !== idx),
          playerLevels: (room.playerLevels || []).filter((_, i) => i !== idx),
          readyUids: (room.readyUids || []).filter((id) => id !== targetUid),
          kickedUids: Array.from(new Set([...(room.kickedUids || []), targetUid])).slice(-20),
          updatedAt: FieldValue.serverTimestamp()
        });
      }
    } else if (action === 'TRANSFER_HOST') {
      const targetUid = String(request.data?.targetUid || '').trim();
      if (!members.includes(targetUid) || targetUid === uid) {
        throw new HttpsError('invalid-argument', 'Target must be an active seated player.');
      }
      tx.update(roomRef, { hostUid: targetUid, updatedAt: FieldValue.serverTimestamp() });
    } else if (action === 'START_MATCH') {
      if (members.length < 2) throw new HttpsError('failed-precondition', 'At least 2 players required to start.');
      tx.update(roomRef, {
        status: 'PLAYING',
        turnStartedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp()
      });
    } else if (action === 'CLOSE_ROOM') {
      tx.update(roomRef, {
        status: 'CLOSED',
        locked: true,
        closeReason: String(request.data?.reason || 'Closed by Room Host').slice(0, 160),
        updatedAt: FieldValue.serverTimestamp()
      });
    } else {
      throw new HttpsError('invalid-argument', 'Unknown lobby action.');
    }
    return { ok: true };
  });
});

exports.sendRoomChatServer = onCall(async (request) => {
  const uid = requireAuth(request);
  const roomId = String(request.data?.roomId || '').trim();
  const rawText = String(request.data?.text || '').trim().replace(/\s+/g, ' ').slice(0, 160);
  const messageType = ['TEXT', 'QUICK', 'EMOJI', 'SYSTEM'].includes(request.data?.messageType)
    ? request.data.messageType
    : 'TEXT';
  if (!roomId || !rawText) throw new HttpsError('invalid-argument', 'roomId and message text required.');

  const [userSnap, roomSnap] = await Promise.all([
    db.collection('users').doc(uid).get(),
    db.collection('match_rooms').doc(roomId).get()
  ]);
  if (!userSnap.exists || !roomSnap.exists) throw new HttpsError('not-found', 'Room or player not found.');
  const room = roomSnap.data();
  if (!(room.memberUids || []).includes(uid)) throw new HttpsError('permission-denied', 'Join room to chat.');
  const user = userSnap.data();
  if (user.suspended) throw new HttpsError('permission-denied', 'Suspended players cannot send messages.');

  const msgRef = roomSnap.ref.collection('messages').doc();
  await msgRef.set({
    roomId,
    senderUid: uid,
    senderName: (user.displayName || 'Player').slice(0, 30),
    senderAvatarIndex: user.avatarIndex || 0,
    senderPlayerCode: user.playerCode || 'PK-100000',
    text: rawText,
    messageType,
    createdAt: FieldValue.serverTimestamp()
  });
  return { messageId: msgRef.id };
});

exports.closeRoomAdminServer = onCall(async (request) => {
  const owner = await requireOwnerAdmin(request, 'closeRoomAdminServer');
  const roomId = String(request.data?.roomId || '').trim();
  const reason = String(request.data?.reason || 'Closed by Owner moderation').trim().slice(0, 160);
  if (!roomId) throw new HttpsError('invalid-argument', 'roomId is required.');

  const roomRef = db.collection('match_rooms').doc(roomId);
  const snap = await roomRef.get();
  if (!snap.exists) throw new HttpsError('not-found', 'Room not found.');
  const room = snap.data();

  await roomRef.update({
    status: 'CLOSED',
    locked: true,
    closeReason: reason,
    updatedAt: FieldValue.serverTimestamp()
  });

  await writeAuditLogEntry(
    owner.uid,
    owner.email,
    'ADMIN_ROOM_CLOSED',
    roomId,
    `Owner closed room ${room.roomCode} (${room.visibility || 'PUBLIC'}): ${reason}`,
    'WARNING'
  );
  return { ok: true, roomId, roomCode: room.roomCode };
});

