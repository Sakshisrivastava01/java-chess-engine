import { ChessApi } from "./api.js";
import { ChessBoardView } from "./board.js";
import { getPieceInfo, parseFenPieces } from "./pieces.js";
import {
  applyBackendState,
  createInitialState,
  getLegalMovesFromSquare,
} from "./state.js";
import { createUiController } from "./ui.js";

let appState = createInitialState();
let requestEpoch = 0;

const ui = createUiController();
const boardView = new ChessBoardView(document.getElementById("chessboard"), {
  onSquareClick: handleSquareClick,
  onMoveDrop: handleMoveDrop,
});

function render() {
  boardView.render(appState);
  ui.renderAll(appState);
}

async function initializeGameSession({ resetUiPrefs = false } = {}) {
  const myEpoch = ++requestEpoch;
  const savedSettings = appState.settings;
  const savedDifficulty = appState.difficulty;
  const savedFlipped = appState.flipped;

  if (resetUiPrefs) {
    appState = createInitialState();
  } else {
    appState = createInitialState();
    appState.settings = savedSettings;
    appState.difficulty = savedDifficulty;
    appState.flipped = savedFlipped;
  }
  appState.busy = true;
  render();

  try {
    await ChessApi.checkHealth();
    if (myEpoch !== requestEpoch) return;

    const created = await ChessApi.createGame(savedDifficulty);
    if (myEpoch !== requestEpoch) return;

    if (!created.sessionId) {
      throw new Error("Backend did not return a valid sessionId.");
    }

    const fullState = await ChessApi.getState(created.sessionId);
    if (myEpoch !== requestEpoch) return;

    appState = applyBackendState(appState, fullState);
    render();
  } catch (err) {
    if (myEpoch !== requestEpoch) return;
    appState.busy = false;
    appState.aiThinking = false;
    appState.backendConnected = false;
    appState.connectionError = err.message || "Unable to reach Java backend.";
    render();
    ui.showToast(`Backend unavailable: ${appState.connectionError}`);
  }
}

function handleSquareClick(square) {
  if (
    !appState.backendConnected ||
    !appState.sessionId ||
    appState.gameOver ||
    appState.resigned ||
    appState.aiThinking ||
    appState.busy ||
    appState.sideToMove !== "WHITE"
  ) {
    return;
  }

  if (appState.selectedSquare && appState.selectedSquare !== square) {
    const matching = getLegalMovesFromSquare(appState, appState.selectedSquare).filter(
      (m) => m.to === square
    );
    if (matching.length > 0) {
      dispatchSelectedMove(matching);
      return;
    }
  }

  if (appState.selectedSquare === square) {
    appState.selectedSquare = null;
    render();
    return;
  }

  const pieceMap = parseFenPieces(appState.fen);
  const fenChar = pieceMap.get(square);
  const pieceInfo = fenChar ? getPieceInfo(fenChar) : null;

  if (pieceInfo && pieceInfo.color === appState.sideToMove) {
    appState.selectedSquare = square;
    render();
  } else if (appState.selectedSquare !== null) {
    appState.selectedSquare = null;
    render();
  }
}

function handleMoveDrop(fromSquare, toSquare) {
  if (
    !appState.backendConnected ||
    !appState.sessionId ||
    appState.gameOver ||
    appState.resigned ||
    appState.aiThinking ||
    appState.busy ||
    appState.sideToMove !== "WHITE"
  ) {
    return;
  }

  const matching = getLegalMovesFromSquare(appState, fromSquare).filter((m) => m.to === toSquare);
  if (matching.length > 0) {
    dispatchSelectedMove(matching);
  } else {
    appState.selectedSquare = null;
    render();
    ui.showToast(`Illegal move: ${fromSquare}${toSquare}`);
  }
}

async function dispatchSelectedMove(matchingMoves) {
  const myEpoch = requestEpoch;
  let chosen = matchingMoves[0];

  if (matchingMoves.length > 1) {
    const promo = await ui.choosePromotion(appState.sideToMove);
    if (myEpoch !== requestEpoch) return;
    if (!promo) {
      appState.selectedSquare = null;
      render();
      return;
    }
    const found = matchingMoves.find((m) => m.promotion === promo);
    if (!found) {
      ui.showToast("Selected promotion option is not available.");
      return;
    }
    chosen = found;
  }

  appState.selectedSquare = null;
  appState.busy = true;
  render();

  try {
    const afterHuman = await ChessApi.submitMove(appState.sessionId, chosen.uci);
    if (myEpoch !== requestEpoch) return;

    appState = applyBackendState(appState, afterHuman);
    render();

    if (appState.gameOver) {
      await announceGameOver(appState);
      return;
    }

    if (appState.sideToMove === "BLACK") {
      await runAiMove(myEpoch);
    }
  } catch (err) {
    if (myEpoch !== requestEpoch) return;
    appState.busy = false;
    await handleBackendError(err, myEpoch);
  }
}

async function runAiMove(myEpoch) {
  appState.aiThinking = true;
  appState.busy = true;
  render();

  try {
    const afterAi = await ChessApi.requestAiMove(appState.sessionId);
    if (myEpoch !== requestEpoch) return;

    appState.aiThinking = false;
    appState = applyBackendState(appState, afterAi);
    render();

    if (appState.gameOver) {
      await announceGameOver(appState);
    }
  } catch (err) {
    if (myEpoch !== requestEpoch) return;
    appState.aiThinking = false;
    appState.busy = false;
    await handleBackendError(err, myEpoch);
  }
}

async function handleBackendError(err, myEpoch) {
  if (err.status === 404) {
    appState.backendConnected = false;
    appState.connectionError = err.message;
    render();
    ui.showToast("Game session expired on server. Click New Game to start a new session.");
    return;
  }

  if (err.isTimeout || !err.status) {
    appState.backendConnected = false;
    appState.connectionError = err.message;
    render();
    ui.showToast(err.message || "Network error communicating with Java backend.");
    return;
  }

  ui.showToast(err.message || "Move rejected by Java engine.");
  if (appState.sessionId) {
    try {
      const synced = await ChessApi.getState(appState.sessionId);
      if (myEpoch !== requestEpoch) return;
      appState = applyBackendState(appState, synced);
    } catch {
      // Preserve current state if resync fails
    }
  }
  render();
}

async function announceGameOver(state) {
  const message = switchStatusMessage(state);
  await ui.showInfoDialog({
    title: "Game Over",
    message,
  });
}

function switchStatusMessage(state) {
  switch (state.status) {
    case "CHECKMATE": {
      const winner = state.sideToMove === "WHITE" ? "Black (Chess Engine)" : "White (You)";
      return `Checkmate! ${winner} wins the game.`;
    }
    case "STALEMATE":
      return "Draw by Stalemate. The side to move has no legal moves.";
    case "DRAW_FIVEFOLD_REPETITION":
      return "Automatic Draw by Fivefold Repetition.";
    case "DRAW_SEVENTY_FIVE_MOVE":
      return "Automatic Draw by Seventy-Five-Move Rule.";
    case "DRAW_INSUFFICIENT_MATERIAL":
      return "Automatic Draw by Insufficient Material.";
    case "DRAW_CLAIMED_THREEFOLD":
      return "Draw claimed by Threefold Repetition.";
    case "DRAW_CLAIMED_FIFTY_MOVE":
      return "Draw claimed by Fifty-Move Rule.";
    default:
      return "Game finished.";
  }
}

function formatMoveLog(state) {
  if (!state.moveHistory.length) {
    return "";
  }
  return state.moveHistory
    .map((row) =>
      row.blackSan ? `${row.moveNumber}. ${row.whiteSan} ${row.blackSan}` : `${row.moveNumber}. ${row.whiteSan}`
    )
    .join(" ");
}

function wireNavigation() {
  const navLinks = document.getElementById("primary-nav");
  const navToggle = document.getElementById("nav-toggle-btn");

  document.querySelectorAll(".nav-link").forEach((btn) => {
    btn.addEventListener("click", () => {
      appState.activeView = btn.dataset.view;
      navLinks.classList.remove("is-open");
      navToggle.setAttribute("aria-expanded", "false");
      render();
    });
  });

  document.getElementById("brand-home").addEventListener("click", (e) => {
    e.preventDefault();
    appState.activeView = "play";
    render();
  });

  document.querySelectorAll("[data-return-play]").forEach((btn) => {
    btn.addEventListener("click", () => {
      appState.activeView = "play";
      render();
    });
  });

  navToggle.addEventListener("click", () => {
    const isOpen = navLinks.classList.toggle("is-open");
    navToggle.setAttribute("aria-expanded", String(isOpen));
  });
}

function wireControls() {
  document.getElementById("btn-flip").addEventListener("click", () => {
    appState.flipped = !appState.flipped;
    render();
    ui.showToast(`Board oriented: ${appState.flipped ? "Black" : "White"} at bottom.`);
  });

  document.getElementById("btn-new-game").addEventListener("click", async () => {
    const ok = await ui.confirmAction({
      title: "Start New Game?",
      message: "This will create a new Java engine session and reset the board.",
      confirmLabel: "New Game",
    });
    if (!ok) return;
    await initializeGameSession();
    if (appState.backendConnected) {
      ui.showToast("New backend game session started.");
    }
  });

  document.getElementById("btn-restart").addEventListener("click", async () => {
    if (!appState.sessionId || appState.busy || appState.aiThinking) return;
    const ok = await ui.confirmAction({
      title: "Restart Current Game?",
      message: "Reset the current backend session back to the starting position?",
      confirmLabel: "Restart",
    });
    if (!ok) return;

    const myEpoch = ++requestEpoch;
    appState.busy = true;
    render();
    try {
      const restarted = await ChessApi.restartGame(appState.sessionId, appState.difficulty);
      if (myEpoch !== requestEpoch) return;
      appState = applyBackendState(appState, restarted);
      render();
      ui.showToast("Game restarted.");
    } catch (err) {
      if (myEpoch !== requestEpoch) return;
      appState.busy = false;
      await handleBackendError(err, myEpoch);
    }
  });

  document.getElementById("btn-undo").addEventListener("click", async () => {
    if (!appState.sessionId || !appState.canUndo || appState.busy || appState.aiThinking) {
      return;
    }
    const myEpoch = ++requestEpoch;
    appState.busy = true;
    render();
    try {
      const afterUndo = await ChessApi.undoTurn(appState.sessionId);
      if (myEpoch !== requestEpoch) return;
      appState = applyBackendState(appState, afterUndo);
      render();
      ui.showToast("Last turn undone.");
    } catch (err) {
      if (myEpoch !== requestEpoch) return;
      appState.busy = false;
      await handleBackendError(err, myEpoch);
    }
  });

  document.getElementById("btn-claim-draw").addEventListener("click", async () => {
    if (!appState.sessionId || !appState.canClaimDraw || appState.busy || appState.aiThinking) {
      return;
    }
    const myEpoch = ++requestEpoch;
    appState.busy = true;
    render();
    try {
      const afterClaim = await ChessApi.claimDraw(appState.sessionId);
      if (myEpoch !== requestEpoch) return;
      appState = applyBackendState(appState, afterClaim);
      render();
      await announceGameOver(appState);
    } catch (err) {
      if (myEpoch !== requestEpoch) return;
      appState.busy = false;
      await handleBackendError(err, myEpoch);
    }
  });

  // Frontend-only resignation (backend GameSession/ChessWebServer does not expose a resign endpoint)
  document.getElementById("btn-resign").addEventListener("click", async () => {
    if (appState.busy || appState.aiThinking || appState.gameOver || appState.resigned) return;
    const ok = await ui.confirmAction({
      title: "Resign Match?",
      message: "Resign this match locally? (The backend engine has no resign state; start a New Game or Restart to play again.)",
      confirmLabel: "Resign",
      danger: true,
    });
    if (!ok) return;
    appState.resigned = true;
    appState.gameOver = true;
    appState.selectedSquare = null;
    render();
    ui.showToast("Match resigned locally (client-only).");
  });

  document.getElementById("btn-copy-fen").addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(appState.fen);
      ui.showToast("FEN copied to clipboard.");
    } catch {
      ui.showToast(`FEN: ${appState.fen}`);
    }
  });

  document.getElementById("btn-copy-pgn").addEventListener("click", async () => {
    const movetext = formatMoveLog(appState);
    if (!movetext) {
      ui.showToast("No moves to copy yet.");
      return;
    }
    try {
      await navigator.clipboard.writeText(movetext);
      ui.showToast("Move history (SAN) copied to clipboard.");
    } catch {
      ui.showToast("Unable to access clipboard.");
    }
  });

  document.getElementById("difficulty-select").addEventListener("change", async (e) => {
    const newDifficulty = e.target.value;
    if (!appState.sessionId || !appState.backendConnected) {
      appState.difficulty = newDifficulty;
      appState.aiInfo.difficulty = newDifficulty;
      render();
      return;
    }
    if (appState.busy || appState.aiThinking) {
      e.target.value = appState.difficulty;
      return;
    }

    const myEpoch = requestEpoch;
    appState.busy = true;
    render();
    try {
      const updated = await ChessApi.setDifficulty(appState.sessionId, newDifficulty);
      if (myEpoch !== requestEpoch) return;
      appState = applyBackendState(appState, updated);
      render();
      ui.showToast(`AI difficulty set to ${appState.aiInfo.label} (Depth ${appState.aiInfo.maxDepth}).`);
    } catch (err) {
      if (myEpoch !== requestEpoch) return;
      appState.busy = false;
      await handleBackendError(err, myEpoch);
    }
  });

  document.getElementById("setting-coords").addEventListener("change", (e) => {
    appState.settings.showCoordinates = e.target.checked;
    render();
  });

  document.getElementById("setting-hints").addEventListener("change", (e) => {
    appState.settings.showLegalHints = e.target.checked;
    render();
  });

  document.getElementById("setting-last-move").addEventListener("change", (e) => {
    appState.settings.highlightLastMove = e.target.checked;
    render();
  });
}

wireNavigation();
wireControls();
initializeGameSession({ resetUiPrefs: true });
