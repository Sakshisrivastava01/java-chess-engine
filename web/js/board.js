import { getPieceAssetPath, getPieceInfo, parseFenPieces } from "./pieces.js";
import { getLegalMovesFromSquare } from "./state.js";

const FILES = ["a", "b", "c", "d", "e", "f", "g", "h"];

export class ChessBoardView {
  constructor(boardElement, { onSquareClick, onMoveDrop }) {
    this.boardElement = boardElement;
    this.onSquareClick = onSquareClick;
    this.onMoveDrop = onMoveDrop;
    this.currentState = null;

    this.dragState = null;
    this.bindPointerEvents();
  }

  render(state) {
    this.currentState = state;
    const pieceMap = parseFenPieces(state.fen);

    this.boardElement.classList.toggle("board-no-coords", !state.settings.showCoordinates);

    const legalFromSelected = getLegalMovesFromSquare(state, state.selectedSquare);
    const legalByTarget = new Map();
    for (const move of legalFromSelected) {
      if (!legalByTarget.has(move.to)) {
        legalByTarget.set(move.to, move);
      }
    }

    const fragment = document.createDocumentFragment();
    const rankOrder = state.flipped ? [0, 1, 2, 3, 4, 5, 6, 7] : [7, 6, 5, 4, 3, 2, 1, 0];
    const fileOrder = state.flipped ? [7, 6, 5, 4, 3, 2, 1, 0] : [0, 1, 2, 3, 4, 5, 6, 7];

    for (let displayRow = 0; displayRow < 8; displayRow++) {
      const rankIdx = rankOrder[displayRow];
      const rankNum = rankIdx + 1;

      for (let displayCol = 0; displayCol < 8; displayCol++) {
        const fileIdx = fileOrder[displayCol];
        const fileChar = FILES[fileIdx];
        const squareName = `${fileChar}${rankNum}`;
        const isLight = (fileIdx + rankIdx) % 2 !== 0;

        const sqEl = document.createElement("div");
        sqEl.className = `square ${isLight ? "light" : "dark"}`;
        sqEl.dataset.square = squareName;
        sqEl.setAttribute("role", "gridcell");
        sqEl.setAttribute("aria-label", squareName);

        if (
          state.settings.highlightLastMove &&
          state.lastMove &&
          (squareName === state.lastMove.from || squareName === state.lastMove.to)
        ) {
          sqEl.classList.add("last-move");
        }

        if (squareName === state.selectedSquare) {
          sqEl.classList.add("selected");
        }

        if (state.inCheck && squareName === state.checkedKingSquare) {
          sqEl.classList.add("in-check");
        }

        if (displayCol === 0) {
          const rankLabel = document.createElement("span");
          rankLabel.className = "coord-rank";
          rankLabel.textContent = String(rankNum);
          sqEl.appendChild(rankLabel);
        }

        if (displayRow === 7) {
          const fileLabel = document.createElement("span");
          fileLabel.className = "coord-file";
          fileLabel.textContent = fileChar;
          sqEl.appendChild(fileLabel);
        }

        const fenChar = pieceMap.get(squareName);
        if (fenChar) {
          sqEl.classList.add("has-piece");
          const pieceInfo = getPieceInfo(fenChar);
          const img = document.createElement("img");
          img.className = "piece-img";
          if (this.dragState?.activeDrag && squareName === this.dragState.fromSquare) {
            img.classList.add("is-dragging-source");
          }
          img.src = getPieceAssetPath(fenChar);
          img.alt = pieceInfo ? pieceInfo.name : fenChar;
          img.draggable = false;
          sqEl.appendChild(img);
        }

        const legalMove = legalByTarget.get(squareName);
        if (legalMove && state.settings.showLegalHints) {
          sqEl.classList.add("legal-target");
          const indicator = document.createElement("span");
          indicator.className = legalMove.capture ? "legal-capture-ring" : "legal-dot";
          sqEl.appendChild(indicator);
        }

        fragment.appendChild(sqEl);
      }
    }

    this.boardElement.replaceChildren(fragment);
  }

  bindPointerEvents() {
    this.boardElement.addEventListener("pointerdown", (e) => {
      if (e.button !== 0 || !this.currentState) {
        return;
      }
      const sqEl = e.target.closest(".square");
      if (!sqEl) {
        return;
      }
      const square = sqEl.dataset.square;
      const pieceMap = parseFenPieces(this.currentState.fen);
      const fenChar = pieceMap.get(square);
      const pieceInfo = fenChar ? getPieceInfo(fenChar) : null;
      const canGrab =
        pieceInfo &&
        pieceInfo.color === this.currentState.sideToMove &&
        !this.currentState.gameOver &&
        !this.currentState.resigned &&
        !this.currentState.aiThinking;

      this.dragState = {
        fromSquare: square,
        startX: e.clientX,
        startY: e.clientY,
        activeDrag: false,
        canGrab,
        fenChar,
        sourceImg: sqEl.querySelector(".piece-img"),
        ghostEl: null,
        squareSize: sqEl.getBoundingClientRect().width,
      };

      if (canGrab && typeof sqEl.setPointerCapture === "function") {
        try {
          this.boardElement.setPointerCapture(e.pointerId);
        } catch {
          // Ignore pointer capture restriction
        }
      }
    });

    this.boardElement.addEventListener("pointermove", (e) => {
      if (!this.dragState || !this.dragState.canGrab) {
        return;
      }
      const dx = e.clientX - this.dragState.startX;
      const dy = e.clientY - this.dragState.startY;
      if (!this.dragState.activeDrag && Math.hypot(dx, dy) > 5) {
        this.dragState.activeDrag = true;
        if (this.dragState.sourceImg) {
          this.dragState.sourceImg.classList.add("is-dragging-source");
        }
        const ghost = document.createElement("img");
        ghost.className = "drag-piece-ghost";
        ghost.src = getPieceAssetPath(this.dragState.fenChar);
        ghost.style.width = `${Math.round(this.dragState.squareSize * 0.85)}px`;
        ghost.style.height = `${Math.round(this.dragState.squareSize * 0.85)}px`;
        document.body.appendChild(ghost);
        this.dragState.ghostEl = ghost;
        if (this.currentState.selectedSquare !== this.dragState.fromSquare) {
          this.onSquareClick(this.dragState.fromSquare);
        }
      }

      if (this.dragState.activeDrag && this.dragState.ghostEl) {
        this.dragState.ghostEl.style.left = `${e.clientX}px`;
        this.dragState.ghostEl.style.top = `${e.clientY}px`;
      }
    });

    const finishPointer = (e) => {
      if (!this.dragState) {
        return;
      }
      const state = this.dragState;
      this.dragState = null;

      if (state.ghostEl) {
        state.ghostEl.remove();
      }
      if (state.sourceImg) {
        state.sourceImg.classList.remove("is-dragging-source");
      }

      if (state.activeDrag) {
        const hit = document.elementFromPoint(e.clientX, e.clientY);
        const targetSq = hit?.closest(".square")?.dataset.square ?? null;
        if (targetSq && targetSq !== state.fromSquare) {
          this.onMoveDrop(state.fromSquare, targetSq);
        }
      } else {
        const hitSq = e.target.closest(".square")?.dataset.square ?? state.fromSquare;
        this.onSquareClick(hitSq);
      }
    };

    this.boardElement.addEventListener("pointerup", finishPointer);
    this.boardElement.addEventListener("pointercancel", () => {
      if (!this.dragState) {
        return;
      }
      if (this.dragState.ghostEl) {
        this.dragState.ghostEl.remove();
      }
      if (this.dragState.sourceImg) {
        this.dragState.sourceImg.classList.remove("is-dragging-source");
      }
      this.dragState = null;
    });
  }
}
