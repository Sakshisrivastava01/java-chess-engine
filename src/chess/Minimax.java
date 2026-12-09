package chess;

import java.util.List;

/**
 * Baseline Negamax (Minimax variant) search without pruning or caching.
 */
public final class Minimax {
    private long nodesSearched;

    public Move findBestMove(ChessBoard board, int depth) {
        if (depth <= 0) {
            throw new IllegalArgumentException("Search depth must be positive");
        }
        nodesSearched = 0;
        List<Move> legalMoves = MoveValidator.generateLegalMoves(board);
        if (legalMoves.isEmpty()) {
            return null;
        }

        Move bestMove = legalMoves.get(0);
        int bestScore = Integer.MIN_VALUE / 2;

        for (Move move : legalMoves) {
            board.makeMove(move);
            int score = -negamax(board, depth - 1, 1);
            board.undoMove();
            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
        }
        return bestMove;
    }

    public int evaluateDepth(ChessBoard board, int depth) {
        nodesSearched = 0;
        return negamax(board, depth, 0);
    }

    private int negamax(ChessBoard board, int depth, int ply) {
        nodesSearched++;
        List<Move> legalMoves = MoveValidator.generateLegalMoves(board);
        if (legalMoves.isEmpty()) {
            return MoveGenerator.isInCheck(board, board.getSideToMove())
                    ? -Evaluation.MATE_SCORE + ply
                    : 0;
        }
        if (board.getHalfmoveClock() >= 150
                || board.getRepetitionCount() >= 3
                || GameManager.isInsufficientMaterial(board)) {
            return 0;
        }
        if (depth <= 0) {
            return Evaluation.evaluate(board);
        }

        int bestScore = Integer.MIN_VALUE / 2;
        for (Move move : legalMoves) {
            board.makeMove(move);
            int score = -negamax(board, depth - 1, ply + 1);
            board.undoMove();
            if (score > bestScore) {
                bestScore = score;
            }
        }
        return bestScore;
    }

    public long getNodesSearched() {
        return nodesSearched;
    }
}
