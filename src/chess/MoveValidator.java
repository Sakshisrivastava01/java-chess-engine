package chess;

import java.util.ArrayList;
import java.util.List;

/**
 * Filters pseudo-legal moves into strictly legal moves and parses player move commands.
 */
public final class MoveValidator {
    private MoveValidator() {
    }

    public static List<Move> generateLegalMoves(ChessBoard board) {
        return filterLegalMoves(board, MoveGenerator.generatePseudoLegalMoves(board));
    }

    public static List<Move> generateLegalCaptures(ChessBoard board) {
        return filterLegalMoves(board, MoveGenerator.generatePseudoLegalCaptures(board));
    }

    private static List<Move> filterLegalMoves(ChessBoard board, List<Move> pseudoMoves) {
        List<Move> legalMoves = new ArrayList<>(pseudoMoves.size());
        Piece.Color side = board.getSideToMove();
        for (Move move : pseudoMoves) {
            board.makeMove(move);
            if (!MoveGenerator.isInCheck(board, side)) {
                legalMoves.add(move);
            }
            board.undoMove();
        }
        return legalMoves;
    }

    public static boolean isMoveLegal(ChessBoard board, Move candidate) {
        if (candidate == null) {
            return false;
        }
        for (Move legal : generateLegalMoves(board)) {
            if (legal.equals(candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Parses a UCI move string (e.g. "e2e4" or "e7e8q") and returns the matching legal Move, or null if invalid/illegal.
     */
    public static Move parseMove(ChessBoard board, String uciInput) {
        if (uciInput == null) {
            return null;
        }
        String uci = uciInput.trim().toLowerCase();
        if (uci.length() != 4 && uci.length() != 5) {
            return null;
        }
        for (Move legal : generateLegalMoves(board)) {
            if (legal.toUci().equals(uci)) {
                return legal;
            }
        }
        return null;
    }
}
