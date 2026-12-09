package chess;

import java.util.HashMap;
import java.util.Map;

/**
 * HashMap-backed transposition table caching evaluated positions keyed by Zobrist hash.
 */
public final class TranspositionTable {
    public enum Flag {
        EXACT,
        LOWER_BOUND,
        UPPER_BOUND
    }

    public static final class Entry {
        private final long key;
        private final int depth;
        private final int score;
        private final Flag flag;
        private final Move bestMove;

        public Entry(long key, int depth, int score, Flag flag, Move bestMove) {
            this.key = key;
            this.depth = depth;
            this.score = score;
            this.flag = flag;
            this.bestMove = bestMove;
        }

        public long getKey() {
            return key;
        }

        public int getDepth() {
            return depth;
        }

        public int getScore() {
            return score;
        }

        public Flag getFlag() {
            return flag;
        }

        public Move getBestMove() {
            return bestMove;
        }
    }

    private static final int DEFAULT_MAX_ENTRIES = 250_000;

    private final Map<Long, Entry> table;
    private final int maxEntries;

    public TranspositionTable() {
        this(DEFAULT_MAX_ENTRIES);
    }

    public TranspositionTable(int maxEntries) {
        this.maxEntries = maxEntries;
        this.table = new HashMap<>(Math.min(maxEntries, 65_536));
    }

    public Entry probe(long zobristKey) {
        return table.get(zobristKey);
    }

    public void store(long zobristKey, int depth, int score, Flag flag, Move bestMove, int ply) {
        if (table.size() >= maxEntries && !table.containsKey(zobristKey)) {
            table.clear();
        }
        Entry existing = table.get(zobristKey);
        if (existing == null || depth >= existing.getDepth()) {
            int normalizedScore = toTableScore(score, ply);
            table.put(zobristKey, new Entry(zobristKey, depth, normalizedScore, flag, bestMove));
        }
    }

    public static int toTableScore(int score, int ply) {
        if (score >= Evaluation.MATE_THRESHOLD) {
            return score + ply;
        }
        if (score <= -Evaluation.MATE_THRESHOLD) {
            return score - ply;
        }
        return score;
    }

    public static int fromTableScore(int score, int ply) {
        if (score >= Evaluation.MATE_THRESHOLD) {
            return score - ply;
        }
        if (score <= -Evaluation.MATE_THRESHOLD) {
            return score + ply;
        }
        return score;
    }

    public void clear() {
        table.clear();
    }

    public int size() {
        return table.size();
    }
}
