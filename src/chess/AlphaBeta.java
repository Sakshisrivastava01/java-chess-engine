package chess;

import java.util.List;

/**
 * Negamax search with Alpha-Beta pruning, move ordering, killer moves,
 * transposition table caching, quiescence search, and deadline cancellation.
 */
public final class AlphaBeta {
    public static final int MAX_PLY = 64;

    public static final class SearchTimeoutException extends RuntimeException {
        public SearchTimeoutException() {
            super(null, null, false, false);
        }
    }

    public static final class SearchResult {
        private final Move bestMove;
        private final int score;
        private final long nodesSearched;

        public SearchResult(Move bestMove, int score, long nodesSearched) {
            this.bestMove = bestMove;
            this.score = score;
            this.nodesSearched = nodesSearched;
        }

        public Move getBestMove() {
            return bestMove;
        }

        public int getScore() {
            return score;
        }

        public long getNodesSearched() {
            return nodesSearched;
        }
    }

    private final TranspositionTable transpositionTable;
    private final Move[][] killerMoves = new Move[MAX_PLY][2];
    private final boolean useQuiescence;

    private long nodesSearched;
    private long deadlineNanos;

    public AlphaBeta(TranspositionTable transpositionTable) {
        this(transpositionTable, true);
    }

    public AlphaBeta(TranspositionTable transpositionTable, boolean useQuiescence) {
        this.transpositionTable = transpositionTable;
        this.useQuiescence = useQuiescence;
    }

    public SearchResult search(ChessBoard board, int depth, long deadlineNanos, Move pvHint) {
        if (depth <= 0) {
            throw new IllegalArgumentException("Search depth must be positive");
        }
        this.nodesSearched = 0;
        this.deadlineNanos = deadlineNanos;
        clearKillers();

        List<Move> legalMoves = MoveValidator.generateLegalMoves(board);
        if (legalMoves.isEmpty()) {
            int terminalScore = MoveGenerator.isInCheck(board, board.getSideToMove())
                    ? -Evaluation.MATE_SCORE
                    : 0;
            return new SearchResult(null, terminalScore, 1);
        }

        TranspositionTable.Entry ttEntry = transpositionTable.probe(board.getZobristHash());
        Move hashMove = pvHint != null ? pvHint : (ttEntry != null ? ttEntry.getBestMove() : null);
        scoreMoves(legalMoves, hashMove, 0);

        int alpha = -Evaluation.MATE_SCORE * 2;
        int beta = Evaluation.MATE_SCORE * 2;
        Move bestMove = legalMoves.get(0);
        int bestScore = Integer.MIN_VALUE / 2;

        for (int i = 0; i < legalMoves.size(); i++) {
            pickNextMove(legalMoves, i);
            Move move = legalMoves.get(i);
            checkTimeoutImmediate();

            board.makeMove(move);
            int score;
            try {
                score = -negamax(board, depth - 1, -beta, -alpha, 1);
            } finally {
                board.undoMove();
            }

            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
            if (score > alpha) {
                alpha = score;
            }
        }

        transpositionTable.store(
                board.getZobristHash(),
                depth,
                bestScore,
                TranspositionTable.Flag.EXACT,
                bestMove,
                0);

        return new SearchResult(bestMove, bestScore, nodesSearched);
    }

    private int negamax(ChessBoard board, int depth, int alpha, int beta, int ply) {
        nodesSearched++;
        checkTimeoutPeriodic();

        if (ply >= MAX_PLY) {
            return Evaluation.evaluate(board);
        }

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
            return useQuiescence
                    ? quiescence(board, alpha, beta, ply, 0)
                    : Evaluation.evaluate(board);
        }

        int originalAlpha = alpha;
        long hash = board.getZobristHash();
        TranspositionTable.Entry entry = transpositionTable.probe(hash);
        Move ttMove = null;
        if (entry != null) {
            ttMove = entry.getBestMove();
            if (entry.getDepth() >= depth) {
                int ttScore = TranspositionTable.fromTableScore(entry.getScore(), ply);
                switch (entry.getFlag()) {
                    case EXACT -> {
                        return ttScore;
                    }
                    case LOWER_BOUND -> alpha = Math.max(alpha, ttScore);
                    case UPPER_BOUND -> beta = Math.min(beta, ttScore);
                }
                if (alpha >= beta) {
                    return ttScore;
                }
            }
        }

        scoreMoves(legalMoves, ttMove, ply);

        Move bestMove = null;
        int bestScore = Integer.MIN_VALUE / 2;

        for (int i = 0; i < legalMoves.size(); i++) {
            pickNextMove(legalMoves, i);
            Move move = legalMoves.get(i);

            board.makeMove(move);
            int score;
            try {
                score = -negamax(board, depth - 1, -beta, -alpha, ply + 1);
            } finally {
                board.undoMove();
            }

            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
            if (score > alpha) {
                alpha = score;
            }
            if (alpha >= beta) {
                if (!move.isCapture() && !move.isPromotion()) {
                    recordKiller(ply, move);
                }
                break;
            }
        }

        TranspositionTable.Flag flag;
        if (bestScore <= originalAlpha) {
            flag = TranspositionTable.Flag.UPPER_BOUND;
        } else if (bestScore >= beta) {
            flag = TranspositionTable.Flag.LOWER_BOUND;
        } else {
            flag = TranspositionTable.Flag.EXACT;
        }

        transpositionTable.store(hash, depth, bestScore, flag, bestMove, ply);
        return bestScore;
    }

    private int quiescence(ChessBoard board, int alpha, int beta, int ply, int qDepth) {
        nodesSearched++;
        checkTimeoutPeriodic();

        if (board.getHalfmoveClock() >= 150 || GameManager.isInsufficientMaterial(board)) {
            return 0;
        }

        boolean inCheck = MoveGenerator.isInCheck(board, board.getSideToMove());
        if (qDepth >= 8 || ply >= MAX_PLY) {
            return Evaluation.evaluate(board);
        }

        if (inCheck) {
            List<Move> evasions = MoveValidator.generateLegalMoves(board);
            if (evasions.isEmpty()) {
                return -Evaluation.MATE_SCORE + ply;
            }
            scoreMoves(evasions, null, ply);
            for (int i = 0; i < evasions.size(); i++) {
                pickNextMove(evasions, i);
                Move move = evasions.get(i);
                board.makeMove(move);
                int score;
                try {
                    score = -quiescence(board, -beta, -alpha, ply + 1, qDepth + 1);
                } finally {
                    board.undoMove();
                }
                if (score >= beta) {
                    return beta;
                }
                if (score > alpha) {
                    alpha = score;
                }
            }
            return alpha;
        }

        int standPat = Evaluation.evaluate(board);
        if (standPat >= beta) {
            return beta;
        }
        if (standPat > alpha) {
            alpha = standPat;
        }

        List<Move> captures = MoveValidator.generateLegalCaptures(board);
        scoreMoves(captures, null, ply);

        for (int i = 0; i < captures.size(); i++) {
            pickNextMove(captures, i);
            Move move = captures.get(i);

            board.makeMove(move);
            int score;
            try {
                score = -quiescence(board, -beta, -alpha, ply + 1, qDepth + 1);
            } finally {
                board.undoMove();
            }
            if (score >= beta) {
                return beta;
            }
            if (score > alpha) {
                alpha = score;
            }
        }

        return alpha;
    }

    private void scoreMoves(List<Move> moves, Move hashMove, int ply) {
        for (Move move : moves) {
            if (hashMove != null && move.equals(hashMove)) {
                move.setScore(1_000_000);
                continue;
            }
            int score = 0;
            if (move.isCapture()) {
                int victimVal = move.getCapturedPiece().getValue();
                int attackerVal = move.getMovedPiece().getValue();
                score += 100_000 + victimVal * 10 - attackerVal;
            }
            if (move.isPromotion()) {
                score += 90_000 + move.getPromotionPiece().getValue();
            }
            if (!move.isCapture() && !move.isPromotion()) {
                if (move.equals(killerMoves[ply][0])) {
                    score += 50_000;
                } else if (move.equals(killerMoves[ply][1])) {
                    score += 40_000;
                } else if (move.isCastling()) {
                    score += 10_000;
                } else {
                    int to = move.getToSquare();
                    if (to == 27 || to == 28 || to == 35 || to == 36) {
                        score += 200;
                    }
                }
            }
            move.setScore(score);
        }
    }

    private static void pickNextMove(List<Move> moves, int startIndex) {
        int bestIdx = startIndex;
        int bestScore = moves.get(startIndex).getScore();
        for (int i = startIndex + 1; i < moves.size(); i++) {
            int s = moves.get(i).getScore();
            if (s > bestScore) {
                bestScore = s;
                bestIdx = i;
            }
        }
        if (bestIdx != startIndex) {
            Move tmp = moves.get(startIndex);
            moves.set(startIndex, moves.get(bestIdx));
            moves.set(bestIdx, tmp);
        }
    }

    private void recordKiller(int ply, Move move) {
        if (ply >= MAX_PLY) {
            return;
        }
        if (!move.equals(killerMoves[ply][0])) {
            killerMoves[ply][1] = killerMoves[ply][0];
            killerMoves[ply][0] = move;
        }
    }

    private void clearKillers() {
        for (int i = 0; i < MAX_PLY; i++) {
            killerMoves[i][0] = null;
            killerMoves[i][1] = null;
        }
    }

    private void checkTimeoutPeriodic() {
        if (deadlineNanos > 0 && (nodesSearched & 511L) == 0 && System.nanoTime() >= deadlineNanos) {
            throw new SearchTimeoutException();
        }
    }

    private void checkTimeoutImmediate() {
        if (deadlineNanos > 0 && System.nanoTime() >= deadlineNanos) {
            throw new SearchTimeoutException();
        }
    }
}
