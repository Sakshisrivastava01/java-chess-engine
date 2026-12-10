export const STARTING_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

export function createInitialState() {
  return {
    // Backend-aligned fields
    sessionId: null,
    fen: STARTING_FEN,
    sideToMove: "WHITE",
    status: "IN_PROGRESS",
    gameOver: false,
    inCheck: false,
    checkedKingSquare: null,
    halfmoveClock: 0,
    fullmoveNumber: 1,
    repetitionCount: 1,
    canUndo: false,
    canClaimDraw: false,
    canClaimThreefold: false,
    canClaimFiftyMove: false,
    lastMove: null,
    legalMoves: [],
    capturedByWhite: [],
    capturedByBlack: [],
    materialAdvantage: 0,
    moveHistory: [],
    difficulty: "MASTER",
    aiInfo: {
      difficulty: "MASTER",
      label: "Master",
      maxDepth: 5,
      timeLimitMs: 3500,
      depthReached: 0,
      nodesSearched: 0,
      scoreCentipawns: 0,
      timedOut: false,
      lastMoveUci: null,
      lastMoveSan: null,
    },

    // Frontend UI state
    flipped: false,
    selectedSquare: null,
    activeView: "play",
    aiThinking: false,
    busy: false,
    backendConnected: false,
    connectionError: null,
    resigned: false,
    settings: {
      showCoordinates: true,
      showLegalHints: true,
      highlightLastMove: true,
    },
  };
}

export function applyBackendState(state, payload) {
  if (!payload || typeof payload !== "object" || typeof payload.fen !== "string") {
    throw new Error("Invalid state payload received from Java backend.");
  }
  return {
    ...state,
    sessionId: payload.sessionId ?? state.sessionId,
    fen: payload.fen,
    sideToMove: payload.sideToMove ?? state.sideToMove,
    status: payload.status ?? state.status,
    gameOver: Boolean(payload.gameOver),
    inCheck: Boolean(payload.inCheck),
    checkedKingSquare: payload.checkedKingSquare ?? null,
    halfmoveClock: payload.halfmoveClock ?? 0,
    fullmoveNumber: payload.fullmoveNumber ?? 1,
    repetitionCount: payload.repetitionCount ?? 1,
    canUndo: Boolean(payload.canUndo),
    canClaimDraw: Boolean(payload.canClaimDraw),
    canClaimThreefold: Boolean(payload.canClaimThreefold),
    canClaimFiftyMove: Boolean(payload.canClaimFiftyMove),
    lastMove: payload.lastMove ?? null,
    legalMoves: Array.isArray(payload.legalMoves) ? payload.legalMoves : [],
    capturedByWhite: Array.isArray(payload.capturedByWhite) ? payload.capturedByWhite : [],
    capturedByBlack: Array.isArray(payload.capturedByBlack) ? payload.capturedByBlack : [],
    materialAdvantage: payload.materialAdvantage ?? 0,
    moveHistory: Array.isArray(payload.moveHistory) ? payload.moveHistory : [],
    difficulty: payload.difficulty ?? state.difficulty,
    aiInfo: payload.aiInfo ? { ...state.aiInfo, ...payload.aiInfo } : state.aiInfo,
    selectedSquare: null,
    resigned: false,
    busy: false,
    backendConnected: true,
    connectionError: null,
  };
}

export function getLegalMovesFromSquare(state, square) {
  if (!square || !Array.isArray(state.legalMoves)) {
    return [];
  }
  return state.legalMoves.filter((m) => m.from === square);
}
