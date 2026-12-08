'use strict';

/**
 * Authoritative 15x15 Ludo Board Engine (mirrors LudoGameEngine.kt & LudoBoardGeometry.kt)
 */

const START_TRACK_INDEX = [0, 13, 26, 39];
const SAFE_OUTER_INDICES = new Set([0, 8, 13, 21, 26, 34, 39, 47]);

function seatMappingForMaxPlayers(maxPlayers) {
  if (maxPlayers === 2) return [0, 2];
  if (maxPlayers === 3) return [0, 1, 2];
  return [0, 1, 2, 3];
}

function toOuterTrackIndex(seatIndex, progress) {
  if (progress < 0 || progress > 50) return null;
  return (START_TRACK_INDEX[seatIndex] + progress) % 52;
}

function legalTokenIndices(progressList, dice) {
  if (dice < 1 || dice > 6) return [];
  const legal = [];
  for (let i = 0; i < 4; i++) {
    const p = progressList[i];
    if (p < 0) {
      if (dice === 6) legal.push(i);
    } else if (p < 56 && p + dice <= 56) {
      legal.push(i);
    }
  }
  return legal;
}

function unflattenBoard(boardTokensFlat) {
  const tokens = [[], [], [], []];
  for (let s = 0; s < 4; s++) {
    for (let t = 0; t < 4; t++) {
      const val = boardTokensFlat[s * 4 + t];
      tokens[s].push(typeof val === 'number' ? val : -1);
    }
  }
  return tokens;
}

function flattenBoard(tokensMatrix) {
  const flat = [];
  for (let s = 0; s < 4; s++) {
    for (let t = 0; t < 4; t++) {
      flat.push(tokensMatrix[s][t]);
    }
  }
  return flat;
}

function activeSeatsSet(room) {
  const mapping = seatMappingForMaxPlayers(room.maxPlayers || 4);
  const forfeited = new Set(room.forfeitedUids || []);
  const active = new Set();
  const members = room.memberUids || [];
  for (let i = 0; i < members.length && i < mapping.length; i++) {
    if (!forfeited.has(members[i])) {
      active.add(mapping[i]);
    }
  }
  return active;
}

function nextActiveTurnSeat(tokensMatrix, activeSeats, currentSeat) {
  for (let offset = 1; offset <= 4; offset++) {
    const candidate = (currentSeat + offset) % 4;
    if (activeSeats.has(candidate) && tokensMatrix[candidate].some((p) => p < 56)) {
      return candidate;
    }
  }
  return currentSeat;
}

function applyAuthoritativeMove(room, seatIndex, tokenIndex, dice) {
  const tokens = unflattenBoard(room.boardTokensFlat || []);
  const activeSeats = activeSeatsSet(room);
  const legal = legalTokenIndices(tokens[seatIndex], dice);
  if (!legal.includes(tokenIndex)) {
    throw new Error('Illegal token move requested');
  }

  const oldProgress = tokens[seatIndex][tokenIndex];
  const newProgress = oldProgress < 0 ? 0 : Math.min(56, oldProgress + dice);
  tokens[seatIndex][tokenIndex] = newProgress;

  const captured = [];
  const landedOuterIdx = toOuterTrackIndex(seatIndex, newProgress);
  if (landedOuterIdx !== null && !SAFE_OUTER_INDICES.has(landedOuterIdx)) {
    for (const otherSeat of activeSeats) {
      if (otherSeat === seatIndex) continue;
      for (let t = 0; t < 4; t++) {
        const otherProg = tokens[otherSeat][t];
        const otherOuter = toOuterTrackIndex(otherSeat, otherProg);
        if (otherOuter === landedOuterIdx) {
          tokens[otherSeat][t] = -1;
          captured.push({ seat: otherSeat, tokenIndex: t });
        }
      }
    }
  }

  const finishedNow = newProgress === 56;
  const playerCompletedAll = tokens[seatIndex].every((p) => p === 56);
  const bonusTurn = !playerCompletedAll && (dice === 6 || captured.length > 0 || finishedNow);
  const nextTurnIndex = bonusTurn && !playerCompletedAll
    ? seatIndex
    : nextActiveTurnSeat(tokens, activeSeats, seatIndex);

  return {
    nextBoardFlat: flattenBoard(tokens),
    capturedCount: captured.length,
    playerCompletedAll,
    bonusTurn,
    nextTurnIndex
  };
}

module.exports = {
  seatMappingForMaxPlayers,
  legalTokenIndices,
  unflattenBoard,
  flattenBoard,
  activeSeatsSet,
  nextActiveTurnSeat,
  applyAuthoritativeMove
};
