import { getPieceAssetPath } from "./pieces.js";

const STATUS_LABELS = {
  IN_PROGRESS: "In Progress",
  CHECK: "Check",
  CHECKMATE: "Checkmate",
  STALEMATE: "Stalemate",
  DRAW_FIVEFOLD_REPETITION: "Draw (Fivefold Repetition)",
  DRAW_SEVENTY_FIVE_MOVE: "Draw (75-Move Rule)",
  DRAW_INSUFFICIENT_MATERIAL: "Draw (Insufficient Material)",
  DRAW_CLAIMED_THREEFOLD: "Draw (Threefold Repetition)",
  DRAW_CLAIMED_FIFTY_MOVE: "Draw (50-Move Rule)",
};

export function createUiController() {
  const els = {
    playerTop: document.getElementById("player-bar-top"),
    playerBottom: document.getElementById("player-bar-bottom"),
    overviewTurnBadge: document.getElementById("overview-turn-badge"),
    overviewStatus: document.getElementById("overview-status"),
    overviewMoveNumber: document.getElementById("overview-move-number"),
    overviewOrientation: document.getElementById("overview-orientation"),
    difficultySelect: document.getElementById("difficulty-select"),
    historyPlyCount: document.getElementById("history-ply-count"),
    historyEmpty: document.getElementById("move-history-empty"),
    historyList: document.getElementById("move-history-list"),
    historyScroll: document.getElementById("move-history-scroll"),
    fullHistoryContainer: document.getElementById("full-history-container"),
    engineThinkingPill: document.getElementById("engine-thinking-pill"),
    engineThinkingText: document.getElementById("engine-thinking-text"),
    engineEval: document.getElementById("engine-eval"),
    engineDepth: document.getElementById("engine-depth"),
    engineNodes: document.getElementById("engine-nodes"),
    engineLastMove: document.getElementById("engine-last-move"),
    engineTimeoutStatus: document.getElementById("engine-timeout-status"),
    engineDifficulty: document.getElementById("engine-difficulty"),
    analysisFenDisplay: document.getElementById("analysis-fen-display"),
    analysisSummary: document.getElementById("analysis-summary"),
    backendStatusDot: document.getElementById("backend-status-dot"),
    backendStatusText: document.getElementById("backend-status-text"),
    btnNewGame: document.getElementById("btn-new-game"),
    btnRestart: document.getElementById("btn-restart"),
    btnUndo: document.getElementById("btn-undo"),
    btnResign: document.getElementById("btn-resign"),
    btnCopyPgn: document.getElementById("btn-copy-pgn"),
    btnClaimDraw: document.getElementById("btn-claim-draw"),
    confirmModal: document.getElementById("confirm-modal"),
    confirmTitle: document.getElementById("confirm-title"),
    confirmMessage: document.getElementById("confirm-message"),
    confirmCancel: document.getElementById("confirm-cancel"),
    confirmAccept: document.getElementById("confirm-accept"),
    promoModal: document.getElementById("promotion-modal"),
    promoGrid: document.getElementById("promo-grid"),
    promoCancel: document.getElementById("promo-cancel"),
    toastContainer: document.getElementById("toast-container"),
  };

  function renderAll(state) {
    renderPlayers(state);
    renderOverview(state);
    renderMoveHistory(state);
    renderEngineInfo(state);
    renderViews(state);
    renderButtons(state);
  }

  function renderPlayers(state) {
    const whitePlayer = {
      color: "WHITE",
      name: "You",
      tag: "White Pieces",
      glyph: "♔",
      captured: state.capturedByWhite,
      advantage: state.materialAdvantage > 0 ? `+${state.materialAdvantage}` : "",
      isTurn: !state.gameOver && !state.resigned && state.sideToMove === "WHITE",
      turnText: state.sideToMove === "WHITE" ? "Your Turn" : "Waiting",
      thinking: false,
    };

    const blackPlayer = {
      color: "BLACK",
      name: "Chess Engine",
      tag: "Black Pieces • Java AI",
      glyph: "♚",
      captured: state.capturedByBlack,
      advantage: state.materialAdvantage < 0 ? `+${Math.abs(state.materialAdvantage)}` : "",
      isTurn: !state.gameOver && !state.resigned && state.sideToMove === "BLACK",
      turnText: state.aiThinking
        ? "Thinking..."
        : state.sideToMove === "BLACK"
          ? "Engine Turn"
          : "Standby",
      thinking: state.aiThinking,
    };

    const topPlayer = state.flipped ? whitePlayer : blackPlayer;
    const bottomPlayer = state.flipped ? blackPlayer : whitePlayer;

    renderPlayerBar(els.playerTop, topPlayer, state);
    renderPlayerBar(els.playerBottom, bottomPlayer, state);
  }

  function renderPlayerBar(container, player, state) {
    container.classList.toggle("is-turn", player.isTurn);

    const capturedHtml = player.captured.length
      ? player.captured
          .map((p) => {
            const src = getPieceAssetPath(p.fenChar);
            return src ? `<img class="captured-piece-icon" src="${src}" alt="${p.type}">` : "";
          })
          .join("")
      : `<span class="player-tag">No captures</span>`;

    const advHtml = player.advantage
      ? `<span class="material-adv mono">${player.advantage}</span>`
      : "";

    const pillClass = player.thinking
      ? "turn-pill thinking"
      : player.isTurn
        ? "turn-pill active"
        : "turn-pill";

    const finalTurnText = state.resigned
      ? "Resigned (Local)"
      : state.gameOver
        ? "Game Over"
        : player.turnText;

    container.innerHTML = `
      <div class="player-identity">
        <div class="color-swatch ${player.color.toLowerCase()}" aria-hidden="true">${player.glyph}</div>
        <div class="player-details">
          <div class="player-name-row">
            <span class="player-name">${player.name}</span>
            <span class="player-tag">${player.tag}</span>
          </div>
          <div class="captured-row">
            ${capturedHtml}
            ${advHtml}
          </div>
        </div>
      </div>
      <span class="${pillClass}">${finalTurnText}</span>
    `;
  }

  function renderOverview(state) {
    if (state.resigned) {
      els.overviewTurnBadge.textContent = "Resigned";
      els.overviewStatus.textContent = "Resigned (Client-Only)";
    } else {
      els.overviewTurnBadge.textContent = state.gameOver
        ? "Finished"
        : state.sideToMove === "WHITE"
          ? "White to Move"
          : "Black to Move";
      els.overviewStatus.textContent = STATUS_LABELS[state.status] ?? state.status;
    }

    els.overviewMoveNumber.textContent = String(state.fullmoveNumber);
    els.overviewOrientation.textContent = state.flipped ? "Black Bottom" : "White Bottom";

    if (els.difficultySelect.value !== state.difficulty) {
      els.difficultySelect.value = state.difficulty;
    }

    els.backendStatusDot.classList.toggle("connected", state.backendConnected);
    if (state.backendConnected) {
      els.backendStatusText.textContent = "Engine Connected";
    } else if (state.connectionError) {
      els.backendStatusText.textContent = "Backend Offline";
    } else {
      els.backendStatusText.textContent = "Connecting...";
    }
  }

  function renderMoveHistory(state) {
    const rows = state.moveHistory;
    const totalPlies = rows.reduce(
      (sum, row) => sum + (row.whiteSan ? 1 : 0) + (row.blackSan ? 1 : 0),
      0
    );
    els.historyPlyCount.textContent = `${totalPlies} ${totalPlies === 1 ? "ply" : "plies"}`;

    if (rows.length === 0) {
      els.historyEmpty.hidden = false;
      els.historyList.hidden = true;
      els.historyList.replaceChildren();
      els.fullHistoryContainer.innerHTML = `<p class="subview-copy">No moves recorded in the current session yet.</p>`;
      return;
    }

    els.historyEmpty.hidden = true;
    els.historyList.hidden = false;

    const fragment = document.createDocumentFragment();
    rows.forEach((row, index) => {
      const isLastRow = index === rows.length - 1;
      const whiteIsLatest = isLastRow && !row.blackSan;
      const blackIsLatest = isLastRow && Boolean(row.blackSan);

      const rowEl = document.createElement("div");
      rowEl.className = "move-row mono";

      const numEl = document.createElement("span");
      numEl.className = "move-num";
      numEl.textContent = `${row.moveNumber}.`;

      const whiteEl = document.createElement("span");
      whiteEl.className = `move-ply${whiteIsLatest ? " latest" : ""}`;
      whiteEl.textContent = row.whiteSan || "";

      const blackEl = document.createElement("span");
      blackEl.className = `move-ply${blackIsLatest ? " latest" : ""}`;
      blackEl.textContent = row.blackSan || "";

      rowEl.append(numEl, whiteEl, blackEl);
      fragment.appendChild(rowEl);
    });

    els.historyList.replaceChildren(fragment);
    els.historyScroll.scrollTop = els.historyScroll.scrollHeight;

    els.fullHistoryContainer.innerHTML = "";
    els.fullHistoryContainer.appendChild(els.historyList.cloneNode(true));
  }

  function formatEvalScore(scoreCentipawns) {
    if (Math.abs(scoreCentipawns) >= 900000) {
      return scoreCentipawns > 0 ? "Mate (AI)" : "Mate (White)";
    }
    const pawns = (scoreCentipawns / 100).toFixed(2);
    return `${scoreCentipawns > 0 ? "+" : ""}${pawns} (AI)`;
  }

  function renderEngineInfo(state) {
    const info = state.aiInfo || {};
    const hasSearchData =
      state.backendConnected && Number(info.depthReached) > 0 && Boolean(info.lastMoveUci);

    els.engineThinkingPill.classList.toggle("active", state.aiThinking);
    els.engineThinkingText.textContent = state.aiThinking
      ? "Searching..."
      : state.backendConnected
        ? "Ready"
        : "Offline";

    els.engineEval.textContent = hasSearchData
      ? formatEvalScore(Number(info.scoreCentipawns))
      : "—";
    els.engineDepth.textContent = hasSearchData
      ? `${info.depthReached} / ${info.maxDepth}`
      : "—";
    els.engineNodes.textContent = hasSearchData
      ? Number(info.nodesSearched).toLocaleString()
      : "—";
    els.engineLastMove.textContent =
      hasSearchData && info.lastMoveSan
        ? `${info.lastMoveSan} (${info.lastMoveUci})`
        : "—";
    els.engineTimeoutStatus.textContent = hasSearchData
      ? info.timedOut
        ? "Time limit hit"
        : "Completed"
      : "—";
    els.engineDifficulty.textContent = info.label
      ? `${info.label} (Depth ${info.maxDepth})`
      : state.difficulty;

    if (els.analysisSummary) {
      els.analysisSummary.textContent = hasSearchData
        ? `Last AI search: depth ${info.depthReached}/${info.maxDepth}, ${Number(info.nodesSearched).toLocaleString()} nodes, eval ${formatEvalScore(Number(info.scoreCentipawns))}.`
        : "Play a move to view search telemetry from the Java Alpha-Beta engine.";
    }
  }

  function renderViews(state) {
    const viewMap = {
      play: document.getElementById("view-play"),
      analysis: document.getElementById("view-analysis"),
      history: document.getElementById("view-history"),
      settings: document.getElementById("view-settings"),
    };

    for (const [name, el] of Object.entries(viewMap)) {
      if (el) {
        el.hidden = state.activeView !== name;
      }
    }

    document.querySelectorAll(".nav-link").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.view === state.activeView);
    });

    if (els.analysisFenDisplay) {
      els.analysisFenDisplay.textContent = state.fen;
    }
  }

  function renderButtons(state) {
    const locked = state.aiThinking || state.busy;
    els.btnRestart.disabled = locked || !state.backendConnected;
    els.btnUndo.disabled = locked || !state.backendConnected || !state.canUndo || state.resigned;
    els.btnResign.disabled = locked || !state.backendConnected || state.gameOver || state.resigned;
    els.btnCopyPgn.disabled = state.moveHistory.length === 0;
    els.btnClaimDraw.disabled =
      locked || !state.backendConnected || !state.canClaimDraw || state.gameOver || state.resigned;
    els.difficultySelect.disabled = locked;
  }

  function showToast(message) {
    const toast = document.createElement("div");
    toast.className = "toast";
    toast.textContent = message;
    els.toastContainer.appendChild(toast);
    setTimeout(() => {
      toast.remove();
    }, 3000);
  }

  function openModal({ title, message, confirmLabel = "Confirm", danger = false, showCancel = true }) {
    return new Promise((resolve) => {
      els.confirmTitle.textContent = title;
      els.confirmMessage.textContent = message;
      els.confirmAccept.textContent = confirmLabel;
      els.confirmAccept.className = `btn ${danger ? "btn-danger" : "btn-primary"}`;
      els.confirmCancel.hidden = !showCancel;
      els.confirmModal.hidden = false;

      const cleanup = (accepted) => {
        els.confirmModal.hidden = true;
        els.confirmCancel.hidden = false;
        els.confirmCancel.removeEventListener("click", onCancel);
        els.confirmAccept.removeEventListener("click", onAccept);
        els.confirmModal.removeEventListener("click", onBackdrop);
        resolve(accepted);
      };

      const onCancel = () => cleanup(false);
      const onAccept = () => cleanup(true);
      const onBackdrop = (e) => {
        if (e.target === els.confirmModal) {
          cleanup(false);
        }
      };

      els.confirmCancel.addEventListener("click", onCancel);
      els.confirmAccept.addEventListener("click", onAccept);
      els.confirmModal.addEventListener("click", onBackdrop);
    });
  }

  function confirmAction(options) {
    return openModal({ ...options, showCancel: true });
  }

  function showInfoDialog({ title, message }) {
    return openModal({ title, message, confirmLabel: "OK", showCancel: false });
  }

  function choosePromotion(color = "WHITE") {
    return new Promise((resolve) => {
      const options = [
        { code: "q", label: "Queen", fenChar: color === "WHITE" ? "Q" : "q" },
        { code: "r", label: "Rook", fenChar: color === "WHITE" ? "R" : "r" },
        { code: "b", label: "Bishop", fenChar: color === "WHITE" ? "B" : "b" },
        { code: "n", label: "Knight", fenChar: color === "WHITE" ? "N" : "n" },
      ];

      els.promoGrid.replaceChildren();
      for (const opt of options) {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "promo-btn";
        btn.innerHTML = `<img src="${getPieceAssetPath(opt.fenChar)}" alt="${opt.label}"><span>${opt.label}</span>`;
        btn.addEventListener("click", () => finish(opt.code));
        els.promoGrid.appendChild(btn);
      }

      els.promoModal.hidden = false;

      const finish = (choice) => {
        els.promoModal.hidden = true;
        els.promoCancel.removeEventListener("click", onCancel);
        resolve(choice);
      };
      const onCancel = () => finish(null);
      els.promoCancel.addEventListener("click", onCancel);
    });
  }

  return {
    renderAll,
    showToast,
    confirmAction,
    showInfoDialog,
    choosePromotion,
  };
}
