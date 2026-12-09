package chess;

/**
 * Heuristic board evaluation combining material, piece-square tables, center control,
 * pawn structure/advancement, piece development, king safety, and mobility.
 */
public final class Evaluation {
    public static final int MATE_SCORE = 1_000_000;
    public static final int MATE_THRESHOLD = 900_000;

    private static final int[] PAWN_PST = {
             0,  0,  0,  0,  0,  0,  0,  0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
             5,  5, 10, 27, 27, 10,  5,  5,
             0,  0,  0, 24, 24,  0,  0,  0,
             5, -5,-10,  0,  0,-10, -5,  5,
             5, 10, 10,-22,-22, 10, 10,  5,
             0,  0,  0,  0,  0,  0,  0,  0
    };

    private static final int[] KNIGHT_PST = {
            -50,-40,-30,-30,-30,-30,-40,-50,
            -40,-20,  0,  0,  0,  0,-20,-40,
            -30,  0, 10, 15, 15, 10,  0,-30,
            -30,  5, 15, 20, 20, 15,  5,-30,
            -30,  0, 15, 20, 20, 15,  0,-30,
            -30,  5, 10, 15, 15, 10,  5,-30,
            -40,-20,  0,  5,  5,  0,-20,-40,
            -50,-40,-30,-30,-30,-30,-40,-50
    };

    private static final int[] BISHOP_PST = {
            -20,-10,-10,-10,-10,-10,-10,-20,
            -10,  0,  0,  0,  0,  0,  0,-10,
            -10,  0,  5, 10, 10,  5,  0,-10,
            -10,  5,  5, 10, 10,  5,  5,-10,
            -10,  0, 10, 10, 10, 10,  0,-10,
            -10, 10, 10, 10, 10, 10, 10,-10,
            -10,  5,  0,  0,  0,  0,  5,-10,
            -20,-10,-10,-10,-10,-10,-10,-20
    };

    private static final int[] ROOK_PST = {
             0,  0,  0,  0,  0,  0,  0,  0,
             5, 10, 10, 10, 10, 10, 10,  5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
            -5,  0,  0,  0,  0,  0,  0, -5,
             0,  0,  0,  5,  5,  0,  0,  0
    };

    private static final int[] QUEEN_PST = {
            -20,-10,-10, -5, -5,-10,-10,-20,
            -10,  0,  0,  0,  0,  0,  0,-10,
            -10,  0,  5,  5,  5,  5,  0,-10,
             -5,  0,  5,  5,  5,  5,  0, -5,
              0,  0,  5,  5,  5,  5,  0, -5,
            -10,  5,  5,  5,  5,  5,  0,-10,
            -10,  0,  5,  0,  0,  0,  0,-10,
            -20,-10,-10, -5, -5,-10,-10,-20
    };

    private static final int[] KING_MIDGAME_PST = {
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -30,-40,-40,-50,-50,-40,-40,-30,
            -20,-30,-30,-40,-40,-30,-30,-20,
            -10,-20,-20,-20,-20,-20,-20,-10,
             20, 20,  0,  0,  0,  0, 20, 20,
             20, 30, 10,  0,  0, 10, 30, 20
    };

    private static final int[] KING_ENDGAME_PST = {
            -50,-40,-30,-20,-20,-30,-40,-50,
            -30,-20,-10,  0,  0,-10,-20,-30,
            -30,-10, 20, 30, 30, 20,-10,-30,
            -30,-10, 30, 40, 40, 30,-10,-30,
            -30,-10, 30, 40, 40, 30,-10,-30,
            -30,-10, 20, 30, 30, 20,-10,-30,
            -30,-30,  0,  0,  0,  0,-30,-30,
            -50,-30,-30,-30,-30,-30,-30,-50
    };

    private static final int[] CENTER_SQUARES = {27, 28, 35, 36}; // d4, e4, d5, e5
    private static final int[] PASSED_PAWN_BONUS = {0, 10, 15, 25, 45, 70, 110, 0};

    private Evaluation() {
    }

    /**
     * Evaluates the position from the side-to-move's perspective (in centipawns).
     */
    public static int evaluate(ChessBoard board) {
        int whiteScore = evaluateWhitePerspective(board);
        return board.getSideToMove() == Piece.Color.WHITE ? whiteScore : -whiteScore;
    }

    /**
     * Evaluates the position from White's perspective (positive favors White, negative favors Black).
     */
    public static int evaluateWhitePerspective(ChessBoard board) {
        int score = 0;
        int nonKingMaterial = 0;
        int[] whitePawnFileCounts = new int[8];
        int[] blackPawnFileCounts = new int[8];

        for (int sq = 0; sq < 64; sq++) {
            Piece piece = board.getPiece(sq);
            if (piece == null) {
                continue;
            }
            if (piece.getType() != Piece.Type.KING && piece.getType() != Piece.Type.PAWN) {
                nonKingMaterial += piece.getValue();
            }
            if (piece == Piece.WHITE_PAWN) {
                whitePawnFileCounts[sq & 7]++;
            } else if (piece == Piece.BLACK_PAWN) {
                blackPawnFileCounts[sq & 7]++;
            }
        }

        boolean endgame = nonKingMaterial <= 2600;

        for (int sq = 0; sq < 64; sq++) {
            Piece piece = board.getPiece(sq);
            if (piece == null) {
                continue;
            }
            int file = sq & 7;
            int rank = sq >>> 3;
            boolean white = piece.isWhite();
            int pstIndex = white ? ((7 - rank) * 8 + file) : (rank * 8 + file);

            int pieceScore = piece.getValue();
            pieceScore += switch (piece.getType()) {
                case PAWN -> PAWN_PST[pstIndex] + evaluatePawnFeatures(board, sq, white, whitePawnFileCounts, blackPawnFileCounts);
                case KNIGHT -> KNIGHT_PST[pstIndex] + evaluateDevelopment(sq, piece, endgame) + evaluateKnightMobility(board, sq, piece.getColor());
                case BISHOP -> BISHOP_PST[pstIndex] + evaluateDevelopment(sq, piece, endgame) + evaluateSliderMobility(board, sq, piece.getColor(), true, false) * 3;
                case ROOK -> ROOK_PST[pstIndex] + evaluateSliderMobility(board, sq, piece.getColor(), false, true) * 2;
                case QUEEN -> QUEEN_PST[pstIndex] + evaluateSliderMobility(board, sq, piece.getColor(), true, true);
                case KING -> endgame ? KING_ENDGAME_PST[pstIndex] : (KING_MIDGAME_PST[pstIndex] + evaluateKingSafety(board, sq, white, whitePawnFileCounts, blackPawnFileCounts));
            };

            score += white ? pieceScore : -pieceScore;
        }

        score += evaluateCenterControl(board);
        return score;
    }

    private static int evaluatePawnFeatures(
            ChessBoard board,
            int sq,
            boolean white,
            int[] whitePawnFileCounts,
            int[] blackPawnFileCounts) {
        int file = sq & 7;
        int rank = sq >>> 3;
        int bonus = 0;

        int[] ownFiles = white ? whitePawnFileCounts : blackPawnFileCounts;
        if (ownFiles[file] > 1) {
            bonus -= 12;
        }

        if (isPassedPawn(board, file, rank, white)) {
            int advancement = white ? rank : (7 - rank);
            bonus += PASSED_PAWN_BONUS[advancement];
        } else {
            int advancement = white ? rank : (7 - rank);
            bonus += advancement * 3;
        }
        return bonus;
    }

    private static boolean isPassedPawn(ChessBoard board, int file, int rank, boolean white) {
        Piece enemyPawn = white ? Piece.BLACK_PAWN : Piece.WHITE_PAWN;
        int startRank = white ? rank + 1 : 0;
        int endRank = white ? 7 : rank - 1;
        for (int r = startRank; r <= endRank; r++) {
            for (int f = Math.max(0, file - 1); f <= Math.min(7, file + 1); f++) {
                if (board.getPiece(r * 8 + f) == enemyPawn) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int evaluateDevelopment(int sq, Piece piece, boolean endgame) {
        if (endgame) {
            return 0;
        }
        if (piece == Piece.WHITE_KNIGHT && (sq == 1 || sq == 6)) return -15;
        if (piece == Piece.WHITE_BISHOP && (sq == 2 || sq == 5)) return -15;
        if (piece == Piece.BLACK_KNIGHT && (sq == 57 || sq == 62)) return -15;
        if (piece == Piece.BLACK_BISHOP && (sq == 58 || sq == 61)) return -15;
        return 10;
    }

    private static int evaluateKingSafety(
            ChessBoard board,
            int kingSq,
            boolean white,
            int[] whitePawnFileCounts,
            int[] blackPawnFileCounts) {
        int file = kingSq & 7;
        int rank = kingSq >>> 3;
        int safety = 0;
        int shieldRank = white ? rank + 1 : rank - 1;
        Piece friendlyPawn = white ? Piece.WHITE_PAWN : Piece.BLACK_PAWN;
        int[] ownPawnFiles = white ? whitePawnFileCounts : blackPawnFileCounts;

        if (shieldRank >= 0 && shieldRank <= 7) {
            for (int f = Math.max(0, file - 1); f <= Math.min(7, file + 1); f++) {
                if (board.getPiece(shieldRank * 8 + f) == friendlyPawn) {
                    safety += 15;
                }
            }
        }
        if (ownPawnFiles[file] == 0) {
            safety -= 20;
        }
        return safety;
    }

    private static int evaluateCenterControl(ChessBoard board) {
        int score = 0;
        for (int sq : CENTER_SQUARES) {
            Piece p = board.getPiece(sq);
            if (p != null) {
                int bonus = (p.getType() == Piece.Type.PAWN) ? 20 : 14;
                score += p.isWhite() ? bonus : -bonus;
            }
            if (MoveGenerator.isSquareAttacked(board, sq, Piece.Color.WHITE)) {
                score += 8;
            }
            if (MoveGenerator.isSquareAttacked(board, sq, Piece.Color.BLACK)) {
                score -= 8;
            }
        }
        return score;
    }

    private static int evaluateKnightMobility(ChessBoard board, int sq, Piece.Color color) {
        int[][] offsets = {
                {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
                {1, -2}, {1, 2}, {2, -1}, {2, 1}
        };
        int file = sq & 7;
        int rank = sq >>> 3;
        int count = 0;
        for (int[] off : offsets) {
            int nf = file + off[0];
            int nr = rank + off[1];
            if (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                Piece target = board.getPiece(nr * 8 + nf);
                if (target == null || target.getColor() != color) {
                    count++;
                }
            }
        }
        return count * 3;
    }

    private static int evaluateSliderMobility(
            ChessBoard board,
            int sq,
            Piece.Color color,
            boolean diagonal,
            boolean orthogonal) {
        int file = sq & 7;
        int rank = sq >>> 3;
        int count = 0;
        if (diagonal) {
            int[][] dirs = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
            count += countRaySquares(board, file, rank, color, dirs);
        }
        if (orthogonal) {
            int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
            count += countRaySquares(board, file, rank, color, dirs);
        }
        return count;
    }

    private static int countRaySquares(ChessBoard board, int file, int rank, Piece.Color color, int[][] dirs) {
        int count = 0;
        for (int[] dir : dirs) {
            int nf = file + dir[0];
            int nr = rank + dir[1];
            while (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                Piece target = board.getPiece(nr * 8 + nf);
                if (target == null) {
                    count++;
                } else {
                    if (target.getColor() != color) {
                        count++;
                    }
                    break;
                }
                nf += dir[0];
                nr += dir[1];
            }
        }
        return count;
    }
}
