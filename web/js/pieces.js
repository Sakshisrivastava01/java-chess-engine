const PIECE_INFO = {
  P: { code: "wP", color: "WHITE", name: "White Pawn" },
  N: { code: "wN", color: "WHITE", name: "White Knight" },
  B: { code: "wB", color: "WHITE", name: "White Bishop" },
  R: { code: "wR", color: "WHITE", name: "White Rook" },
  Q: { code: "wQ", color: "WHITE", name: "White Queen" },
  K: { code: "wK", color: "WHITE", name: "White King" },
  p: { code: "bP", color: "BLACK", name: "Black Pawn" },
  n: { code: "bN", color: "BLACK", name: "Black Knight" },
  b: { code: "bB", color: "BLACK", name: "Black Bishop" },
  r: { code: "bR", color: "BLACK", name: "Black Rook" },
  q: { code: "bQ", color: "BLACK", name: "Black Queen" },
  k: { code: "bK", color: "BLACK", name: "Black King" },
};

const FILES = ["a", "b", "c", "d", "e", "f", "g", "h"];

export function getPieceInfo(fenChar) {
  return PIECE_INFO[fenChar] ?? null;
}

export function getPieceAssetPath(fenChar) {
  const info = getPieceInfo(fenChar);
  return info ? `assets/pieces/${info.code}.svg` : null;
}

/**
 * Parses only the piece-placement segment of a FEN string into a map of square -> fenChar.
 */
export function parseFenPieces(fen) {
  const squares = new Map();
  if (!fen || typeof fen !== "string") {
    return squares;
  }
  const placement = fen.trim().split(/\s+/)[0];
  if (!placement) {
    return squares;
  }

  const ranks = placement.split("/");
  if (ranks.length !== 8) {
    return squares;
  }

  for (let r = 0; r < 8; r++) {
    const rankNumber = 8 - r;
    let fileIndex = 0;
    for (const ch of ranks[r]) {
      if (ch >= "1" && ch <= "8") {
        fileIndex += Number(ch);
      } else if (PIECE_INFO[ch] && fileIndex < 8) {
        const square = `${FILES[fileIndex]}${rankNumber}`;
        squares.set(square, ch);
        fileIndex += 1;
      }
    }
  }
  return squares;
}
