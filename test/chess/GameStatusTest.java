package chess;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests check, checkmate, stalemate, threefold/fivefold repetition, 50/75-move rules,
 * insufficient material draws, and full undo state restoration.
 */
public final class GameStatusTest {
    public static void main(String[] args) {
        runAll();
        System.out.println("GameStatusTest: ALL TESTS PASSED");
    }

    public static void runAll() {
        testCheckAndCheckmate();
        testStalemate();
        testThreefoldAndFivefoldRepetition();
        testFiftyAndSeventyFiveMoveRules();
        testCheckmatePrecedenceOverSeventyFiveMoveRule();
        testInsufficientMaterial();
        testCompleteUndoStateRestoration();
    }

    private static void testCheckAndCheckmate() {
        ChessBoard board = new ChessBoard();
        GameManager gm = new GameManager(board);

        assertEquals(GameManager.GameStatus.IN_PROGRESS, gm.getStatus(), "Initial status IN_PROGRESS");
        assertTrue(gm.tryPlayUciMove("f2f3"), "f2f3");
        assertTrue(gm.tryPlayUciMove("e7e5"), "e7e5");
        assertTrue(gm.tryPlayUciMove("g2g4"), "g2g4");
        assertTrue(gm.tryPlayUciMove("d8h4"), "d8h4#");

        assertEquals(GameManager.GameStatus.CHECKMATE, gm.getStatus(), "Fool's mate detected");
        assertTrue(gm.isGameOver(), "Game over on checkmate");

        ChessBoard checkOnly = new ChessBoard("4k3/8/8/8/8/8/4R3/4K3 b - - 0 1");
        GameManager checkGm = new GameManager(checkOnly);
        assertEquals(GameManager.GameStatus.CHECK, checkGm.getStatus(), "Check status detected");
        assertFalse(checkGm.isGameOver(), "Game not over on check alone");
    }

    private static void testStalemate() {
        ChessBoard stalemate = new ChessBoard("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        GameManager gm = new GameManager(stalemate);
        assertEquals(GameManager.GameStatus.STALEMATE, gm.getStatus(), "Stalemate detected");
        assertTrue(gm.isGameOver(), "Game over on stalemate");
    }

    private static void testThreefoldAndFivefoldRepetition() {
        ChessBoard board = new ChessBoard();
        GameManager gm = new GameManager(board);

        String[] cycle = {"g1f3", "g8f6", "f3g1", "f6g8"};
        // Cycle 1 -> position repeats 2nd time
        for (String m : cycle) {
            assertTrue(gm.tryPlayUciMove(m), "Cycle 1 move " + m);
        }
        assertFalse(gm.canClaimThreefoldRepetition(), "Cannot claim threefold after 2 occurrences");
        assertFalse(gm.claimDraw(), "claimDraw returns false before 3 occurrences");

        // Cycle 2 -> 3rd occurrence
        for (String m : cycle) {
            assertTrue(gm.tryPlayUciMove(m), "Cycle 2 move " + m);
        }
        assertTrue(gm.canClaimThreefoldRepetition(), "Can claim threefold after 3 occurrences");
        assertEquals(GameManager.GameStatus.IN_PROGRESS, gm.getStatus(), "Threefold is not automatic");

        // Cycle 3 -> 4th occurrence
        for (String m : cycle) {
            assertTrue(gm.tryPlayUciMove(m), "Cycle 3 move " + m);
        }
        // Cycle 4 -> 5th occurrence -> automatic draw
        for (String m : cycle) {
            assertTrue(gm.tryPlayUciMove(m), "Cycle 4 move " + m);
        }
        assertEquals(GameManager.GameStatus.DRAW_FIVEFOLD_REPETITION, gm.getStatus(), "Fivefold repetition automatic");
        assertTrue(gm.isGameOver(), "Game over on fivefold repetition");

        // Test explicit claim at 3rd occurrence
        ChessBoard claimBoard = new ChessBoard();
        GameManager claimGm = new GameManager(claimBoard);
        for (int c = 0; c < 2; c++) {
            for (String m : cycle) {
                assertTrue(claimGm.tryPlayUciMove(m), "Claim cycle move " + m);
            }
        }
        assertTrue(claimGm.claimDraw(), "Claim threefold succeeds");
        assertEquals(GameManager.GameStatus.DRAW_CLAIMED_THREEFOLD, claimGm.getStatus(), "Claimed threefold status");
    }

    private static void testFiftyAndSeventyFiveMoveRules() {
        ChessBoard clock99 = new ChessBoard("4k3/8/8/8/8/8/4R3/4K3 w - - 99 50");
        GameManager gm99 = new GameManager(clock99);
        assertFalse(gm99.canClaimFiftyMoveRule(), "Cannot claim 50-move at halfmoveClock=99");
        assertTrue(gm99.tryPlayUciMove("e2d2"), "Non-pawn non-capture increments clock to 100");
        assertTrue(gm99.canClaimFiftyMoveRule(), "Can claim 50-move at halfmoveClock=100");
        assertEquals(GameManager.GameStatus.IN_PROGRESS, gm99.getStatus(), "d2 does not check e8, status IN_PROGRESS");

        assertTrue(gm99.claimDraw(), "Claim 50-move succeeds");
        assertEquals(GameManager.GameStatus.DRAW_CLAIMED_FIFTY_MOVE, gm99.getStatus(), "Claimed 50-move status");

        ChessBoard clock149 = new ChessBoard("4k3/8/8/8/8/8/4R3/4K3 w - - 149 75");
        GameManager gm149 = new GameManager(clock149);
        assertTrue(gm149.tryPlayUciMove("e2d2"), "Increment clock to 150");
        assertEquals(GameManager.GameStatus.DRAW_SEVENTY_FIVE_MOVE, gm149.getStatus(), "75-move automatic draw");
        assertTrue(gm149.isGameOver(), "Game over on 75-move rule");
    }

    private static void testCheckmatePrecedenceOverSeventyFiveMoveRule() {
        // White delivers checkmate on the 150th halfmove -> must be CHECKMATE, not 75-move draw
        ChessBoard board = new ChessBoard("6k1/5ppp/8/8/8/8/4R3/6K1 w - - 149 75");
        GameManager gm = new GameManager(board);
        assertTrue(gm.tryPlayUciMove("e2e8"), "Back-rank mate on halfmove 150");
        assertEquals(GameManager.GameStatus.CHECKMATE, gm.getStatus(), "Checkmate takes precedence over 75-move");
    }

    private static void testInsufficientMaterial() {
        assertInsufficient("4k3/8/8/8/8/8/8/4K3 w - - 0 1", true, "K vs K");
        assertInsufficient("4k3/8/8/8/8/8/4B3/4K3 w - - 0 1", true, "K+B vs K");
        assertInsufficient("4k3/8/8/8/8/8/4N3/4K3 w - - 0 1", true, "K+N vs K");
        // c1 (file 2, rank 0 -> dark) and f8 (file 5, rank 7 -> dark)
        assertInsufficient("4kb2/8/8/8/8/8/8/2B1K3 w - - 0 1", true, "K+B vs K+B same color");
        // c1 (dark) and c8 (file 2, rank 7 -> light)
        assertInsufficient("2b1k3/8/8/8/8/8/8/2B1K3 w - - 0 1", false, "K+B vs K+B opposite color");
        assertInsufficient("4k3/8/8/8/8/8/4R3/4K3 w - - 0 1", false, "K+R vs K");
        assertInsufficient("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1", false, "K+P vs K");
    }

    private static void assertInsufficient(String fen, boolean expected, String label) {
        ChessBoard board = new ChessBoard(fen);
        assertEquals(expected, GameManager.isInsufficientMaterial(board), label);
    }

    private static void testCompleteUndoStateRestoration() {
        ChessBoard board = new ChessBoard("r3k2r/1pp2ppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP2PPP/R3K2R w KQkq - 4 10");
        GameManager gm = new GameManager(board);

        List<String> fens = new ArrayList<>();
        List<Long> hashes = new ArrayList<>();
        List<Integer> rights = new ArrayList<>();
        List<Integer> epSquares = new ArrayList<>();
        List<Integer> clocks = new ArrayList<>();
        List<Integer> fullmoves = new ArrayList<>();

        String[] moves = {"e1g1", "e8c8", "h2h4", "d6d5", "e4d5", "f6d5", "f3e5", "c6e5"};
        for (String move : moves) {
            fens.add(board.toFen());
            hashes.add(board.getZobristHash());
            rights.add(board.getCastlingRights());
            epSquares.add(board.getEnPassantSquare());
            clocks.add(board.getHalfmoveClock());
            fullmoves.add(board.getFullmoveNumber());
            assertTrue(gm.tryPlayUciMove(move), "Play move " + move);
        }

        for (int i = moves.length - 1; i >= 0; i--) {
            assertTrue(gm.undoSingleMove(), "Undo move " + i);
            assertEquals(fens.get(i), board.toFen(), "FEN restored at step " + i);
            assertEquals(hashes.get(i).longValue(), board.getZobristHash(), "Hash restored at step " + i);
            assertEquals(rights.get(i).intValue(), board.getCastlingRights(), "Castling rights restored at step " + i);
            assertEquals(epSquares.get(i).intValue(), board.getEnPassantSquare(), "EP square restored at step " + i);
            assertEquals(clocks.get(i).intValue(), board.getHalfmoveClock(), "Halfmove clock restored at step " + i);
            assertEquals(fullmoves.get(i).intValue(), board.getFullmoveNumber(), "Fullmove restored at step " + i);
        }

        // Test undoPlayerTurn undoes 2 half-moves when White is to move
        assertTrue(gm.tryPlayUciMove("e1g1"), "White plays");
        assertTrue(gm.tryPlayUciMove("e8c8"), "Black plays");
        assertEquals(2, gm.undoPlayerTurn(), "undoPlayerTurn undoes 2 half-moves");
        assertEquals(fens.get(0), board.toFen(), "Board back to initial state after undoPlayerTurn");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " | expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertEquals(long expected, long actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + " | expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message);
        }
    }
}
