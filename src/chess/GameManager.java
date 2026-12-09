package chess;

import java.util.List;

/**
 * Coordinates legal game flow, end-of-game status, draw rules, and undo operations.
 */
public final class GameManager {
    public enum GameStatus {
        IN_PROGRESS,
        CHECK,
        CHECKMATE,
        STALEMATE,
        DRAW_FIVEFOLD_REPETITION,
        DRAW_SEVENTY_FIVE_MOVE,
        DRAW_INSUFFICIENT_MATERIAL,
        DRAW_CLAIMED_THREEFOLD,
        DRAW_CLAIMED_FIFTY_MOVE
    }

    private final ChessBoard board;
    private GameStatus claimedDrawStatus;

    public GameManager(ChessBoard board) {
        this.board = board;
    }

    public ChessBoard getBoard() {
        return board;
    }

    public List<Move> getLegalMoves() {
        return MoveValidator.generateLegalMoves(board);
    }

    public boolean tryPlayUciMove(String uci) {
        if (isGameOver()) {
            return false;
        }
        Move move = MoveValidator.parseMove(board, uci);
        if (move == null) {
            return false;
        }
        board.makeMove(move);
        claimedDrawStatus = null;
        return true;
    }

    public void playMove(Move move) {
        if (!MoveValidator.isMoveLegal(board, move)) {
            throw new IllegalArgumentException("Illegal move: " + move);
        }
        board.makeMove(move);
        claimedDrawStatus = null;
    }

    public int undoPlayerTurn() {
        claimedDrawStatus = null;
        int historySize = board.getMoveHistorySize();
        if (historySize == 0) {
            return 0;
        }
        int toUndo = (board.getSideToMove() == Piece.Color.WHITE && historySize >= 2) ? 2 : 1;
        for (int i = 0; i < toUndo; i++) {
            board.undoMove();
        }
        return toUndo;
    }

    public boolean undoSingleMove() {
        claimedDrawStatus = null;
        if (board.getMoveHistorySize() == 0) {
            return false;
        }
        board.undoMove();
        return true;
    }

    public boolean canClaimThreefoldRepetition() {
        return board.getRepetitionCount() >= 3;
    }

    public boolean canClaimFiftyMoveRule() {
        return board.getHalfmoveClock() >= 100;
    }

    public boolean canClaimDraw() {
        return !isGameOver() && (canClaimThreefoldRepetition() || canClaimFiftyMoveRule());
    }

    public boolean claimDraw() {
        if (claimedDrawStatus != null) {
            return false;
        }
        if (canClaimThreefoldRepetition()) {
            claimedDrawStatus = GameStatus.DRAW_CLAIMED_THREEFOLD;
            return true;
        }
        if (canClaimFiftyMoveRule()) {
            claimedDrawStatus = GameStatus.DRAW_CLAIMED_FIFTY_MOVE;
            return true;
        }
        return false;
    }

    public GameStatus getStatus() {
        if (claimedDrawStatus != null) {
            return claimedDrawStatus;
        }
        List<Move> legalMoves = MoveValidator.generateLegalMoves(board);
        boolean inCheck = MoveGenerator.isInCheck(board, board.getSideToMove());
        if (legalMoves.isEmpty()) {
            return inCheck ? GameStatus.CHECKMATE : GameStatus.STALEMATE;
        }
        if (board.getHalfmoveClock() >= 150) {
            return GameStatus.DRAW_SEVENTY_FIVE_MOVE;
        }
        if (board.getRepetitionCount() >= 5) {
            return GameStatus.DRAW_FIVEFOLD_REPETITION;
        }
        if (isInsufficientMaterial(board)) {
            return GameStatus.DRAW_INSUFFICIENT_MATERIAL;
        }
        return inCheck ? GameStatus.CHECK : GameStatus.IN_PROGRESS;
    }

    public boolean isGameOver() {
        GameStatus status = getStatus();
        return status != GameStatus.IN_PROGRESS && status != GameStatus.CHECK;
    }

    public static boolean isInsufficientMaterial(ChessBoard board) {
        int knights = 0;
        boolean hasLightBishop = false;
        boolean hasDarkBishop = false;

        for (int sq = 0; sq < 64; sq++) {
            Piece piece = board.getPiece(sq);
            if (piece == null) {
                continue;
            }
            switch (piece.getType()) {
                case PAWN, ROOK, QUEEN -> {
                    return false;
                }
                case KNIGHT -> knights++;
                case BISHOP -> {
                    int rank = sq >>> 3;
                    int file = sq & 7;
                    if (((rank + file) & 1) == 0) {
                        hasDarkBishop = true;
                    } else {
                        hasLightBishop = true;
                    }
                }
                case KING -> {
                    // Kings are always present
                }
            }
        }

        if (knights == 0 && !hasLightBishop && !hasDarkBishop) {
            return true;
        }
        if (knights == 1 && !hasLightBishop && !hasDarkBishop) {
            return true;
        }
        return knights == 0 && !(hasLightBishop && hasDarkBishop);
    }
}
