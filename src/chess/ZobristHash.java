package chess;

import java.util.Random;

/**
 * Deterministic 64-bit Zobrist hashing for board positions.
 */
public final class ZobristHash {
    private static final long[][] PIECE_KEYS = new long[Piece.values().length][64];
    private static final long SIDE_TO_MOVE_KEY;
    private static final long[] CASTLING_KEYS = new long[16];
    private static final long[] EN_PASSANT_FILE_KEYS = new long[8];

    static {
        Random random = new Random(0x5EED_C4E5_5123_4567L);
        for (int p = 0; p < Piece.values().length; p++) {
            for (int sq = 0; sq < 64; sq++) {
                PIECE_KEYS[p][sq] = random.nextLong();
            }
        }
        SIDE_TO_MOVE_KEY = random.nextLong();
        for (int i = 0; i < 16; i++) {
            CASTLING_KEYS[i] = random.nextLong();
        }
        for (int file = 0; file < 8; file++) {
            EN_PASSANT_FILE_KEYS[file] = random.nextLong();
        }
    }

    private ZobristHash() {
    }

    public static long pieceKey(Piece piece, int square) {
        return PIECE_KEYS[piece.ordinal()][square];
    }

    public static long sideToMoveKey() {
        return SIDE_TO_MOVE_KEY;
    }

    public static long castlingKey(int castlingRights) {
        return CASTLING_KEYS[castlingRights & 0xF];
    }

    public static long enPassantFileKey(int file) {
        return EN_PASSANT_FILE_KEYS[file];
    }

    public static long computeHash(ChessBoard board) {
        long hash = 0L;
        for (int sq = 0; sq < 64; sq++) {
            Piece piece = board.getPiece(sq);
            if (piece != null) {
                hash ^= PIECE_KEYS[piece.ordinal()][sq];
            }
        }
        if (board.getSideToMove() == Piece.Color.BLACK) {
            hash ^= SIDE_TO_MOVE_KEY;
        }
        hash ^= CASTLING_KEYS[board.getCastlingRights() & 0xF];
        int epFile = board.getEffectiveEnPassantFile();
        if (epFile != -1) {
            hash ^= EN_PASSANT_FILE_KEYS[epFile];
        }
        return hash;
    }
}
