package chess;

/**
 * Snapshot of irreversible and turn-specific state saved before applying a move.
 */
public final class GameState {
    private final int castlingRights;
    private final int enPassantSquare;
    private final int halfmoveClock;
    private final int fullmoveNumber;
    private final Piece.Color sideToMove;
    private final Piece capturedPiece;
    private final int capturedSquare;
    private final long zobristHash;
    private final int effectiveEpFile;
    private final Move move;

    public GameState(
            int castlingRights,
            int enPassantSquare,
            int halfmoveClock,
            int fullmoveNumber,
            Piece.Color sideToMove,
            Piece capturedPiece,
            int capturedSquare,
            long zobristHash,
            int effectiveEpFile,
            Move move) {
        this.castlingRights = castlingRights;
        this.enPassantSquare = enPassantSquare;
        this.halfmoveClock = halfmoveClock;
        this.fullmoveNumber = fullmoveNumber;
        this.sideToMove = sideToMove;
        this.capturedPiece = capturedPiece;
        this.capturedSquare = capturedSquare;
        this.zobristHash = zobristHash;
        this.effectiveEpFile = effectiveEpFile;
        this.move = move;
    }

    public int getCastlingRights() {
        return castlingRights;
    }

    public int getEnPassantSquare() {
        return enPassantSquare;
    }

    public int getHalfmoveClock() {
        return halfmoveClock;
    }

    public int getFullmoveNumber() {
        return fullmoveNumber;
    }

    public Piece.Color getSideToMove() {
        return sideToMove;
    }

    public Piece getCapturedPiece() {
        return capturedPiece;
    }

    public int getCapturedSquare() {
        return capturedSquare;
    }

    public long getZobristHash() {
        return zobristHash;
    }

    public int getEffectiveEpFile() {
        return effectiveEpFile;
    }

    public Move getMove() {
        return move;
    }
}
