package chess;

import java.util.List;

/**
 * Tests Perft node counts, illegal move filtering, and Zobrist hash consistency.
 */
public final class MoveGeneratorTest {
    public static void main(String[] args) {
        runAll();
        System.out.println("MoveGeneratorTest: ALL TESTS PASSED");
    }

    public static void runAll() {
        testStartingPositionPerft();
        testKiwipetePerft();
        testEnPassantPinPerft();
        testIllegalMoveRejection();
        testZobristHashConsistency();
    }

    private static void testStartingPositionPerft() {
        ChessBoard board = new ChessBoard();
        assertEquals(20L, Perft.perft(board, 1), "Starting perft depth 1");
        assertEquals(400L, Perft.perft(board, 2), "Starting perft depth 2");
        assertEquals(8_902L, Perft.perft(board, 3), "Starting perft depth 3");
        assertEquals(197_281L, Perft.perft(board, 4), "Starting perft depth 4");
    }

    private static void testKiwipetePerft() {
        ChessBoard board = new ChessBoard("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        assertEquals(48L, Perft.perft(board, 1), "Kiwipete perft depth 1");
        assertEquals(2_039L, Perft.perft(board, 2), "Kiwipete perft depth 2");
        assertEquals(97_862L, Perft.perft(board, 3), "Kiwipete perft depth 3");
    }

    private static void testEnPassantPinPerft() {
        ChessBoard board = new ChessBoard("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1");
        assertEquals(14L, Perft.perft(board, 1), "Position 3 perft depth 1");
        assertEquals(191L, Perft.perft(board, 2), "Position 3 perft depth 2");
        assertEquals(2_812L, Perft.perft(board, 3), "Position 3 perft depth 3");
        assertEquals(43_238L, Perft.perft(board, 4), "Position 3 perft depth 4");
    }

    private static void testIllegalMoveRejection() {
        ChessBoard start = new ChessBoard();
        assertNull(MoveValidator.parseMove(start, null), "Null move rejected");
        assertNull(MoveValidator.parseMove(start, ""), "Empty move rejected");
        assertNull(MoveValidator.parseMove(start, "e7e5"), "Opponent piece move rejected");
        assertNull(MoveValidator.parseMove(start, "e4e5"), "Empty square move rejected");
        assertNull(MoveValidator.parseMove(start, "e1e2"), "Friendly capture rejected");
        assertNull(MoveValidator.parseMove(start, "e2e5"), "Triple pawn push rejected");
        assertNull(MoveValidator.parseMove(start, "z9z9"), "Invalid square rejected");

        // Pinned knight on e2 cannot leave e-file because Black rook is on e8 and White king is on e1
        ChessBoard pinnedBoard = new ChessBoard("4r3/8/8/8/8/8/4N3/4K3 w - - 0 1");
        assertNull(MoveValidator.parseMove(pinnedBoard, "e2c3"), "Pinned piece move rejected");
        assertNull(MoveValidator.parseMove(pinnedBoard, "e1e2"), "King cannot capture/occupy friendly square");
        assertNotNull(MoveValidator.parseMove(pinnedBoard, "e1d1"), "King can step off e-file");
        ChessBoard checkMoveBoard = new ChessBoard("4r3/8/8/8/8/8/8/4K3 w - - 0 1");
        assertNull(MoveValidator.parseMove(checkMoveBoard, "e1e2"), "King cannot step into rook check on e2");
        assertNotNull(MoveValidator.parseMove(checkMoveBoard, "e1d1"), "King can escape check to d1");
    }

    private static void testZobristHashConsistency() {
        ChessBoard board = new ChessBoard("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        verifyHashRecursive(board, 2);
    }

    private static void verifyHashRecursive(ChessBoard board, int depth) {
        assertEquals(ZobristHash.computeHash(board), board.getZobristHash(), "Incremental Zobrist matches full hash");
        if (depth == 0) {
            return;
        }
        List<Move> moves = MoveValidator.generateLegalMoves(board);
        for (Move move : moves) {
            board.makeMove(move);
            verifyHashRecursive(board, depth - 1);
            board.undoMove();
            assertEquals(ZobristHash.computeHash(board), board.getZobristHash(), "Zobrist restored after undo");
        }
    }

    private static void assertEquals(long expected, long actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + " | expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertNull(Object obj, String message) {
        if (obj != null) {
            throw new AssertionError(message + " | expected null but got: " + obj);
        }
    }

    private static void assertNotNull(Object obj, String message) {
        if (obj == null) {
            throw new AssertionError(message + " | expected non-null");
        }
    }
}
