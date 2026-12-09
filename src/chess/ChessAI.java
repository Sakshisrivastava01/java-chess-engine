package chess;

import java.util.List;

/**
 * Coordinates iterative deepening search using Alpha-Beta pruning and a transposition table.
 * Guarantees returning a legal move whenever at least one legal move exists, even on timeout.
 */
public final class ChessAI {
    private static final int DEFAULT_MAX_DEPTH = 5;
    private static final long DEFAULT_TIME_LIMIT_MS = 3000L;

    private final TranspositionTable transpositionTable;
    private final AlphaBeta alphaBeta;

    private int maxDepth;
    private long timeLimitMs;

    private int lastDepthReached;
    private long lastNodesSearched;
    private int lastScore;
    private boolean lastTimedOut;

    public ChessAI() {
        this(DEFAULT_MAX_DEPTH, DEFAULT_TIME_LIMIT_MS);
    }

    public ChessAI(int maxDepth, long timeLimitMs) {
        if (maxDepth <= 0) {
            throw new IllegalArgumentException("maxDepth must be positive");
        }
        if (timeLimitMs < 0) {
            throw new IllegalArgumentException("timeLimitMs must not be negative");
        }
        this.maxDepth = maxDepth;
        this.timeLimitMs = timeLimitMs;
        this.transpositionTable = new TranspositionTable();
        this.alphaBeta = new AlphaBeta(transpositionTable, true);
    }

    public Move chooseBestMove(ChessBoard board) {
        List<Move> legalMoves = MoveValidator.generateLegalMoves(board);
        if (legalMoves.isEmpty()) {
            return null;
        }

        Move bestMove = legalMoves.get(0);
        int bestScore = 0;
        int completedDepth = 0;
        long totalNodes = 0;
        boolean timedOut = false;

        long deadlineNanos = (timeLimitMs > 0)
                ? System.nanoTime() + timeLimitMs * 1_000_000L
                : 0L;

        for (int depth = 1; depth <= maxDepth; depth++) {
            try {
                AlphaBeta.SearchResult result = alphaBeta.search(board, depth, deadlineNanos, bestMove);
                totalNodes += result.getNodesSearched();
                if (result.getBestMove() != null) {
                    bestMove = result.getBestMove();
                    bestScore = result.getScore();
                }
                completedDepth = depth;

                if (Math.abs(bestScore) >= Evaluation.MATE_THRESHOLD) {
                    break;
                }
                if (deadlineNanos > 0 && System.nanoTime() >= deadlineNanos) {
                    timedOut = true;
                    break;
                }
            } catch (AlphaBeta.SearchTimeoutException timeout) {
                timedOut = true;
                break;
            }
        }

        this.lastDepthReached = completedDepth;
        this.lastNodesSearched = totalNodes;
        this.lastScore = bestScore;
        this.lastTimedOut = timedOut;
        return bestMove;
    }

    public int getMaxDepth() {
        return maxDepth;
    }

    public void setMaxDepth(int maxDepth) {
        if (maxDepth <= 0) {
            throw new IllegalArgumentException("maxDepth must be positive");
        }
        this.maxDepth = maxDepth;
    }

    public long getTimeLimitMs() {
        return timeLimitMs;
    }

    public void setTimeLimitMs(long timeLimitMs) {
        if (timeLimitMs < 0) {
            throw new IllegalArgumentException("timeLimitMs must not be negative");
        }
        this.timeLimitMs = timeLimitMs;
    }

    public int getLastDepthReached() {
        return lastDepthReached;
    }

    public long getLastNodesSearched() {
        return lastNodesSearched;
    }

    public int getLastScore() {
        return lastScore;
    }

    public boolean wasLastSearchTimedOut() {
        return lastTimedOut;
    }

    public void clearCache() {
        transpositionTable.clear();
    }

    public int getTranspositionTableSize() {
        return transpositionTable.size();
    }
}
