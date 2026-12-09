package chess;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Perft (performance test) utility to verify move generation accuracy against known node counts.
 */
public final class Perft {
    private Perft() {
    }

    public static long perft(ChessBoard board, int depth) {
        if (depth == 0) {
            return 1L;
        }
        List<Move> moves = MoveValidator.generateLegalMoves(board);
        if (depth == 1) {
            return moves.size();
        }
        long nodes = 0L;
        for (Move move : moves) {
            board.makeMove(move);
            nodes += perft(board, depth - 1);
            board.undoMove();
        }
        return nodes;
    }

    public static Map<String, Long> divide(ChessBoard board, int depth) {
        Map<String, Long> results = new LinkedHashMap<>();
        List<Move> moves = MoveValidator.generateLegalMoves(board);
        for (Move move : moves) {
            board.makeMove(move);
            long nodes = (depth <= 1) ? 1L : perft(board, depth - 1);
            board.undoMove();
            results.put(move.toUci(), nodes);
        }
        return results;
    }

    public static void main(String[] args) {
        ChessBoard board = new ChessBoard();
        for (int depth = 1; depth <= 4; depth++) {
            long start = System.nanoTime();
            long nodes = perft(board, depth);
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            System.out.printf("Depth %d: %,d nodes (%d ms)%n", depth, nodes, elapsedMs);
        }
    }
}
