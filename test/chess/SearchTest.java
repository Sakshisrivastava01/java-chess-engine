package chess;

/**
 * Tests AI move legality, tactical search accuracy (mate-in-1, mate-in-2, hanging piece),
 * Minimax vs Alpha-Beta equivalence, and search timeout handling.
 */
public final class SearchTest {
    public static void main(String[] args) {
        runAll();
        System.out.println("SearchTest: ALL TESTS PASSED");
    }

    public static void runAll() {
        testAiReturnsLegalMoves();
        testMateInOneAndMateInTwo();
        testCapturesHangingQueen();
        testMinimaxAndAlphaBetaEquivalence();
        testSearchTimeoutReturnsLegalMoveAndPreservesBoard();
    }

    private static void testAiReturnsLegalMoves() {
        ChessBoard start = new ChessBoard();
        ChessAI ai = new ChessAI(3, 2000L);
        Move m1 = ai.chooseBestMove(start);
        assertNotNull(m1, "AI returns move from start");
        assertTrue(MoveValidator.isMoveLegal(start, m1), "Start move is legal");

        // In-check position: AI must choose a legal check evasion
        ChessBoard inCheck = new ChessBoard("4k3/8/8/8/8/8/4R3/4K3 b - - 0 1");
        Move evasion = ai.chooseBestMove(inCheck);
        assertNotNull(evasion, "AI returns evasion move");
        assertTrue(MoveValidator.isMoveLegal(inCheck, evasion), "Evasion move is legal");
    }

    private static void testMateInOneAndMateInTwo() {
        // Black to move: Qa5# or Qh4#? Let's set White king on g1, pawns f2/g2/h2, Black rook on e2 -> Re1#
        ChessBoard mateIn1 = new ChessBoard("6k1/5ppp/8/8/8/8/4rPPP/6K1 b - - 0 1");
        ChessAI ai = new ChessAI(3, 2000L);
        Move best1 = ai.chooseBestMove(mateIn1);
        assertNotNull(best1, "Mate-in-1 move found");
        assertEquals("e2e1", best1.toUci(), "AI finds Re1# mate in 1");

        // Mate-in-2: White to move: 1. Qxf7+ Kh8 2. Qxf8# (or 1. Qxh7+ etc.)
        // Let's use crisp Morphy-style back-rank mate in 2:
        // White: Kg1, Qd5, Re1; Black: Kg8, pawns f7, g7, h7 (Wait: White Qf7+ Kh8 Re8# -> wait if f7 undefended)
        // Position: 6k1/5ppp/8/3Q4/8/8/8/4R1K1 w - - 0 1 -> 1. Qd8+ or Re8# is mate in 1!
        // Make Re1 blocked or guarded: Black rook on e8, White Qd5 + Re1 -> 1. Qxf7+ Kh8 2. Rxe8#
        ChessBoard mateIn2 = new ChessBoard("4r1k1/5ppp/8/3Q4/8/8/6PP/4R1K1 w - - 0 1");
        // Actually 1. Rxe8# is already mate in 1! Let's put Black king on h8, Black rook on d8, White Queen on b3, Rook on e1, Bishop on b2?
        // Simpler mate in 2: Black Kg8, pawns f7, g7, h7, Black rook on a8, Black knight on f8 (blocking e8? no, knight on g6?):
        // White: Qf6, Rg1, Kh1; Black: Kg8, Rf8, pawns f7, g7, h7 -> wait 1. Qxg7# is mate in 1.
        // Classic smothered/back-rank mate in 2 (no mate in 1):
        // White: Kg1, Qf7? No: White Qh5, Bc4; Black Kg8, pawns f7, g7, h7 -> 1. Qxf7+ Kh8 2. Qg8+ Rxg8? No!
        // Let's construct an unmistakable forced mate-in-2:
        // White: Kg1, Qa4, Rd1; Black: Kg8, Rb8, pawns f7, g7, h7 -> 1. Qe8+ Rxe8 2. Rxe8#? Need Rd1 on e1!
        // Wait: 1. Qe8+ Rxe8 2. Rxe8# works if White has Qa4 and Re1 and Black has Kg8, Rb8, pawns f7,g7,h7!
        // Check: Is 1. Rxe8+ mate in 1? No, Rb8 doesn't guard e8! Oh: if Black has Rb8, 1. Qe8+ Rxe8 2. Rxe8#? Black rook on b8 CAN capture on e8! And if White plays 1. Re8+, Black plays Rxe8 (not mate in 1!). Wait: if Black plays 1...Rxe8 on 1. Qe8+, White plays 2. Rxe8#. If Black doesn't play Rxe8, Black has no other move on 1. Qe8+!
        ChessBoard forcedMate2 = new ChessBoard("1r4k1/5ppp/8/8/Q7/8/6PP/4R1K1 w - - 0 1");
        ChessAI aiMate2 = new ChessAI(4, 3000L);
        Move m2 = aiMate2.chooseBestMove(forcedMate2);
        assertNotNull(m2, "Mate-in-2 move found");
        // Both Qe8+ and Re8+ lead to mate in 2:
        // 1. Qe8+ Rxe8 2. Rxe8# OR 1. Re8+ Rxe8 2. Qxe8#
        assertTrue("a4e8".equals(m2.toUci()) || "e1e8".equals(m2.toUci()),
                "AI finds forced mate-in-2 (got " + m2.toUci() + ")");
        assertTrue(aiMate2.getLastScore() >= Evaluation.MATE_THRESHOLD,
                "AI recognizes mate score: " + aiMate2.getLastScore());
    }

    private static void testCapturesHangingQueen() {
        // White queen on d4 is completely undefended; Black knight on c6 can capture it (c6xd4)
        ChessBoard board = new ChessBoard("4k3/8/2n5/8/3Q4/8/8/4K3 b - - 0 1");
        ChessAI ai = new ChessAI(3, 2000L);
        Move move = ai.chooseBestMove(board);
        assertNotNull(move, "AI finds move");
        assertEquals("c6d4", move.toUci(), "AI captures hanging queen");
    }

    private static void testMinimaxAndAlphaBetaEquivalence() {
        ChessBoard board = new ChessBoard("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3");
        int depth = 3;

        Minimax minimax = new Minimax();
        int minimaxScore = minimax.evaluateDepth(board, depth);
        long minimaxNodes = minimax.getNodesSearched();

        TranspositionTable tt = new TranspositionTable();
        AlphaBeta alphaBeta = new AlphaBeta(tt, false);
        AlphaBeta.SearchResult abResult = alphaBeta.search(board, depth, 0L, null);

        assertEquals(minimaxScore, abResult.getScore(),
                "AlphaBeta (without quiescence) matches exact Minimax score at depth " + depth);
        assertTrue(abResult.getNodesSearched() < minimaxNodes,
                "AlphaBeta searches fewer nodes (" + abResult.getNodesSearched() + ") than Minimax (" + minimaxNodes + ")");
    }

    private static void testSearchTimeoutReturnsLegalMoveAndPreservesBoard() {
        String complexFen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
        ChessBoard board = new ChessBoard(complexFen);
        long originalHash = board.getZobristHash();

        ChessAI ai = new ChessAI(10, 2L); // 2 ms timeout on deep search
        Move move = ai.chooseBestMove(board);

        assertNotNull(move, "AI must still return a move on tight timeout");
        assertTrue(MoveValidator.isMoveLegal(board, move), "Returned move on timeout must be legal");
        assertEquals(complexFen, board.toFen(), "Board FEN must remain untouched after search timeout");
        assertEquals(originalHash, board.getZobristHash(), "Board Zobrist hash untouched after timeout");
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

    private static void assertNotNull(Object obj, String message) {
        if (obj == null) {
            throw new AssertionError(message + " | expected non-null");
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
