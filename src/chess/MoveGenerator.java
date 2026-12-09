package chess;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates pseudo-legal moves and detects square attacks and check conditions.
 */
public final class MoveGenerator {
    private static final int[][] KNIGHT_OFFSETS = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
    };

    private static final int[][] KING_OFFSETS = {
            {-1, -1}, {-1, 0}, {-1, 1},
            {0, -1},           {0, 1},
            {1, -1},  {1, 0},  {1, 1}
    };

    private static final int[][] BISHOP_DIRS = {
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };

    private static final int[][] ROOK_DIRS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1}
    };

    private static final int[][] QUEEN_DIRS = {
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1},
            {-1, 0},  {1, 0},  {0, -1}, {0, 1}
    };

    private static final Piece.Type[] PROMOTION_TYPES = {
            Piece.Type.QUEEN, Piece.Type.ROOK, Piece.Type.BISHOP, Piece.Type.KNIGHT
    };

    private MoveGenerator() {
    }

    public static List<Move> generatePseudoLegalMoves(ChessBoard board) {
        return generatePseudoLegalMoves(board, false);
    }

    public static List<Move> generatePseudoLegalCaptures(ChessBoard board) {
        return generatePseudoLegalMoves(board, true);
    }

    private static List<Move> generatePseudoLegalMoves(ChessBoard board, boolean capturesOnly) {
        List<Move> moves = new ArrayList<>(capturesOnly ? 16 : 48);
        Piece.Color side = board.getSideToMove();

        for (int sq = 0; sq < 64; sq++) {
            Piece piece = board.getPiece(sq);
            if (piece == null || piece.getColor() != side) {
                continue;
            }
            switch (piece.getType()) {
                case PAWN -> generatePawnMoves(board, sq, piece, capturesOnly, moves);
                case KNIGHT -> generateStepMoves(board, sq, piece, KNIGHT_OFFSETS, capturesOnly, moves);
                case BISHOP -> generateSlidingMoves(board, sq, piece, BISHOP_DIRS, capturesOnly, moves);
                case ROOK -> generateSlidingMoves(board, sq, piece, ROOK_DIRS, capturesOnly, moves);
                case QUEEN -> generateSlidingMoves(board, sq, piece, QUEEN_DIRS, capturesOnly, moves);
                case KING -> {
                    generateStepMoves(board, sq, piece, KING_OFFSETS, capturesOnly, moves);
                    if (!capturesOnly) {
                        generateCastlingMoves(board, sq, piece, moves);
                    }
                }
            }
        }
        return moves;
    }

    private static void generatePawnMoves(
            ChessBoard board,
            int sq,
            Piece pawn,
            boolean capturesOnly,
            List<Move> moves) {
        Piece.Color side = pawn.getColor();
        int file = sq & 7;
        int rank = sq >>> 3;
        int dir = (side == Piece.Color.WHITE) ? 8 : -8;
        int startRank = (side == Piece.Color.WHITE) ? 1 : 6;
        int promoRank = (side == Piece.Color.WHITE) ? 7 : 0;

        int oneStep = sq + dir;
        if (oneStep >= 0 && oneStep < 64 && board.getPiece(oneStep) == null) {
            int destRank = oneStep >>> 3;
            if (destRank == promoRank) {
                addPromotions(sq, oneStep, pawn, null, capturesOnly, moves);
            } else if (!capturesOnly) {
                moves.add(new Move(sq, oneStep, pawn));
                if (rank == startRank) {
                    int twoStep = oneStep + dir;
                    if (board.getPiece(twoStep) == null) {
                        moves.add(new Move(sq, twoStep, pawn));
                    }
                }
            }
        }

        int epSquare = board.getEnPassantSquare();
        for (int df = -1; df <= 1; df += 2) {
            int targetFile = file + df;
            if (targetFile < 0 || targetFile > 7) {
                continue;
            }
            int targetSq = sq + dir + df;
            if (targetSq < 0 || targetSq >= 64) {
                continue;
            }
            Piece targetPiece = board.getPiece(targetSq);
            if (targetPiece != null && targetPiece.getColor() != side) {
                if ((targetSq >>> 3) == promoRank) {
                    addPromotions(sq, targetSq, pawn, targetPiece, false, moves);
                } else {
                    moves.add(new Move(sq, targetSq, pawn, targetPiece));
                }
            } else if (targetSq == epSquare) {
                Piece capturedPawn = Piece.of(side.opposite(), Piece.Type.PAWN);
                moves.add(new Move(sq, targetSq, pawn, capturedPawn, null, true, false));
            }
        }
    }

    private static void addPromotions(
            int from,
            int to,
            Piece pawn,
            Piece captured,
            boolean queenOnlyForQuietQuiescence,
            List<Move> moves) {
        Piece.Color side = pawn.getColor();
        if (queenOnlyForQuietQuiescence && captured == null) {
            moves.add(new Move(from, to, pawn, null, Piece.of(side, Piece.Type.QUEEN), false, false));
            return;
        }
        for (Piece.Type promoType : PROMOTION_TYPES) {
            moves.add(new Move(from, to, pawn, captured, Piece.of(side, promoType), false, false));
        }
    }

    private static void generateStepMoves(
            ChessBoard board,
            int sq,
            Piece piece,
            int[][] offsets,
            boolean capturesOnly,
            List<Move> moves) {
        int file = sq & 7;
        int rank = sq >>> 3;
        Piece.Color side = piece.getColor();

        for (int[] offset : offsets) {
            int nf = file + offset[0];
            int nr = rank + offset[1];
            if (nf < 0 || nf > 7 || nr < 0 || nr > 7) {
                continue;
            }
            int targetSq = nr * 8 + nf;
            Piece target = board.getPiece(targetSq);
            if (target == null) {
                if (!capturesOnly) {
                    moves.add(new Move(sq, targetSq, piece));
                }
            } else if (target.getColor() != side) {
                moves.add(new Move(sq, targetSq, piece, target));
            }
        }
    }

    private static void generateSlidingMoves(
            ChessBoard board,
            int sq,
            Piece piece,
            int[][] dirs,
            boolean capturesOnly,
            List<Move> moves) {
        int startFile = sq & 7;
        int startRank = sq >>> 3;
        Piece.Color side = piece.getColor();

        for (int[] dir : dirs) {
            int nf = startFile + dir[0];
            int nr = startRank + dir[1];
            while (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                int targetSq = nr * 8 + nf;
                Piece target = board.getPiece(targetSq);
                if (target == null) {
                    if (!capturesOnly) {
                        moves.add(new Move(sq, targetSq, piece));
                    }
                } else {
                    if (target.getColor() != side) {
                        moves.add(new Move(sq, targetSq, piece, target));
                    }
                    break;
                }
                nf += dir[0];
                nr += dir[1];
            }
        }
    }

    private static void generateCastlingMoves(ChessBoard board, int kingSq, Piece king, List<Move> moves) {
        Piece.Color side = king.getColor();
        Piece.Color enemy = side.opposite();
        int rights = board.getCastlingRights();

        if (side == Piece.Color.WHITE && kingSq == 4) {
            if ((rights & ChessBoard.CASTLE_WK) != 0
                    && board.getPiece(7) == Piece.WHITE_ROOK
                    && board.getPiece(5) == null
                    && board.getPiece(6) == null
                    && !isSquareAttacked(board, 4, enemy)
                    && !isSquareAttacked(board, 5, enemy)
                    && !isSquareAttacked(board, 6, enemy)) {
                moves.add(new Move(4, 6, king, null, null, false, true));
            }
            if ((rights & ChessBoard.CASTLE_WQ) != 0
                    && board.getPiece(0) == Piece.WHITE_ROOK
                    && board.getPiece(3) == null
                    && board.getPiece(2) == null
                    && board.getPiece(1) == null
                    && !isSquareAttacked(board, 4, enemy)
                    && !isSquareAttacked(board, 3, enemy)
                    && !isSquareAttacked(board, 2, enemy)) {
                moves.add(new Move(4, 2, king, null, null, false, true));
            }
        } else if (side == Piece.Color.BLACK && kingSq == 60) {
            if ((rights & ChessBoard.CASTLE_BK) != 0
                    && board.getPiece(63) == Piece.BLACK_ROOK
                    && board.getPiece(61) == null
                    && board.getPiece(62) == null
                    && !isSquareAttacked(board, 60, enemy)
                    && !isSquareAttacked(board, 61, enemy)
                    && !isSquareAttacked(board, 62, enemy)) {
                moves.add(new Move(60, 62, king, null, null, false, true));
            }
            if ((rights & ChessBoard.CASTLE_BQ) != 0
                    && board.getPiece(56) == Piece.BLACK_ROOK
                    && board.getPiece(59) == null
                    && board.getPiece(58) == null
                    && board.getPiece(57) == null
                    && !isSquareAttacked(board, 60, enemy)
                    && !isSquareAttacked(board, 59, enemy)
                    && !isSquareAttacked(board, 58, enemy)) {
                moves.add(new Move(60, 58, king, null, null, false, true));
            }
        }
    }

    public static boolean isInCheck(ChessBoard board, Piece.Color color) {
        int kingSq = board.getKingSquare(color);
        if (kingSq == -1) {
            return false;
        }
        return isSquareAttacked(board, kingSq, color.opposite());
    }

    public static boolean isSquareAttacked(ChessBoard board, int targetSq, Piece.Color attackerColor) {
        int file = targetSq & 7;
        int rank = targetSq >>> 3;

        Piece enemyPawn = Piece.of(attackerColor, Piece.Type.PAWN);
        if (attackerColor == Piece.Color.WHITE) {
            if (rank > 0) {
                if (file > 0 && board.getPiece(targetSq - 9) == enemyPawn) return true;
                if (file < 7 && board.getPiece(targetSq - 7) == enemyPawn) return true;
            }
        } else {
            if (rank < 7) {
                if (file > 0 && board.getPiece(targetSq + 7) == enemyPawn) return true;
                if (file < 7 && board.getPiece(targetSq + 9) == enemyPawn) return true;
            }
        }

        Piece enemyKnight = Piece.of(attackerColor, Piece.Type.KNIGHT);
        for (int[] offset : KNIGHT_OFFSETS) {
            int nf = file + offset[0];
            int nr = rank + offset[1];
            if (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                if (board.getPiece(nr * 8 + nf) == enemyKnight) {
                    return true;
                }
            }
        }

        Piece enemyKing = Piece.of(attackerColor, Piece.Type.KING);
        for (int[] offset : KING_OFFSETS) {
            int nf = file + offset[0];
            int nr = rank + offset[1];
            if (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                if (board.getPiece(nr * 8 + nf) == enemyKing) {
                    return true;
                }
            }
        }

        Piece enemyBishop = Piece.of(attackerColor, Piece.Type.BISHOP);
        Piece enemyQueen = Piece.of(attackerColor, Piece.Type.QUEEN);
        for (int[] dir : BISHOP_DIRS) {
            int nf = file + dir[0];
            int nr = rank + dir[1];
            while (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                Piece p = board.getPiece(nr * 8 + nf);
                if (p != null) {
                    if (p == enemyBishop || p == enemyQueen) {
                        return true;
                    }
                    break;
                }
                nf += dir[0];
                nr += dir[1];
            }
        }

        Piece enemyRook = Piece.of(attackerColor, Piece.Type.ROOK);
        for (int[] dir : ROOK_DIRS) {
            int nf = file + dir[0];
            int nr = rank + dir[1];
            while (nf >= 0 && nf <= 7 && nr >= 0 && nr <= 7) {
                Piece p = board.getPiece(nr * 8 + nf);
                if (p != null) {
                    if (p == enemyRook || p == enemyQueen) {
                        return true;
                    }
                    break;
                }
                nf += dir[0];
                nr += dir[1];
            }
        }

        return false;
    }
}
