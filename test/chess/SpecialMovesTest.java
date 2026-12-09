package chess;

/**
 * Tests castling (both sides, rights updates, legality), en passant (including pins),
 * and all four pawn promotion options.
 */
public final class SpecialMovesTest {
    public static void main(String[] args) {
        runAll();
        System.out.println("SpecialMovesTest: ALL TESTS PASSED");
    }

    public static void runAll() {
        testCastlingBothSidesWhiteAndBlack();
        testCastlingRestrictions();
        testCastlingRightsUpdateOnKingRookAndCapture();
        testEnPassantAndExpiration();
        testEnPassantHorizontalPin();
        testAllFourPromotionsQuietAndCapture();
    }

    private static void testCastlingBothSidesWhiteAndBlack() {
        ChessBoard wk = new ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        Move castleWk = MoveValidator.parseMove(wk, "e1g1");
        assertNotNull(castleWk, "White kingside castling legal");
        assertTrue(castleWk.isCastling(), "Move flagged as castling");
        wk.makeMove(castleWk);
        assertEquals(Piece.WHITE_KING, wk.getPiece(Move.algebraicToSquare("g1")), "White king on g1");
        assertEquals(Piece.WHITE_ROOK, wk.getPiece(Move.algebraicToSquare("f1")), "White rook on f1");
        assertNull(wk.getPiece(Move.algebraicToSquare("h1")), "h1 empty");
        assertEquals(ChessBoard.CASTLE_BK | ChessBoard.CASTLE_BQ, wk.getCastlingRights(), "White rights cleared");

        ChessBoard wq = new ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        Move castleWq = MoveValidator.parseMove(wq, "e1c1");
        assertNotNull(castleWq, "White queenside castling legal");
        wq.makeMove(castleWq);
        assertEquals(Piece.WHITE_KING, wq.getPiece(Move.algebraicToSquare("c1")), "White king on c1");
        assertEquals(Piece.WHITE_ROOK, wq.getPiece(Move.algebraicToSquare("d1")), "White rook on d1");
        assertNull(wq.getPiece(Move.algebraicToSquare("a1")), "a1 empty");

        ChessBoard bk = new ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1");
        Move castleBk = MoveValidator.parseMove(bk, "e8g8");
        assertNotNull(castleBk, "Black kingside castling legal");
        bk.makeMove(castleBk);
        assertEquals(Piece.BLACK_KING, bk.getPiece(Move.algebraicToSquare("g8")), "Black king on g8");
        assertEquals(Piece.BLACK_ROOK, bk.getPiece(Move.algebraicToSquare("f8")), "Black rook on f8");

        ChessBoard bq = new ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1");
        Move castleBq = MoveValidator.parseMove(bq, "e8c8");
        assertNotNull(castleBq, "Black queenside castling legal");
        bq.makeMove(castleBq);
        assertEquals(Piece.BLACK_KING, bq.getPiece(Move.algebraicToSquare("c8")), "Black king on c8");
        assertEquals(Piece.BLACK_ROOK, bq.getPiece(Move.algebraicToSquare("d8")), "Black rook on d8");
    }

    private static void testCastlingRestrictions() {
        // King in check
        ChessBoard inCheck = new ChessBoard("4r3/8/8/8/8/8/8/R3K2R w KQ - 0 1");
        assertNull(MoveValidator.parseMove(inCheck, "e1g1"), "Cannot castle kingside out of check");
        assertNull(MoveValidator.parseMove(inCheck, "e1c1"), "Cannot castle queenside out of check");

        // Passing through attacked square f1
        ChessBoard throughCheck = new ChessBoard("5r2/8/8/8/8/8/8/R3K2R w KQ - 0 1");
        assertNull(MoveValidator.parseMove(throughCheck, "e1g1"), "Cannot castle through f1 check");
        assertNotNull(MoveValidator.parseMove(throughCheck, "e1c1"), "Queenside castling still legal");

        // Landing on attacked square g1
        ChessBoard intoCheck = new ChessBoard("6r1/8/8/8/8/8/8/R3K2R w KQ - 0 1");
        assertNull(MoveValidator.parseMove(intoCheck, "e1g1"), "Cannot castle into g1 check");

        // Blocked on b1 (rook path, king doesn't pass b1, still illegal)
        ChessBoard blockedB1 = new ChessBoard("4k3/8/8/8/8/8/8/RN2K2R w KQ - 0 1");
        assertNull(MoveValidator.parseMove(blockedB1, "e1c1"), "Cannot castle queenside with b1 occupied");
    }

    private static void testCastlingRightsUpdateOnKingRookAndCapture() {
        ChessBoard board = new ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        board.makeMove(MoveValidator.parseMove(board, "h1h2")); // White moves h1 rook
        assertEquals(ChessBoard.CASTLE_WQ | ChessBoard.CASTLE_BK | ChessBoard.CASTLE_BQ,
                board.getCastlingRights(), "Moving h1 rook revokes WK right only");

        // Black captures a1 rook via bishop or rook? Let's test capturing h8 rook from h1-h8
        ChessBoard captureRook = new ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        captureRook.makeMove(MoveValidator.parseMove(captureRook, "h1h8"));
        assertEquals(ChessBoard.CASTLE_WQ | ChessBoard.CASTLE_BQ,
                captureRook.getCastlingRights(), "Capturing h8 rook revokes both WK and BK");

        // King moves and returns -> rights stay gone
        ChessBoard kingMove = new ChessBoard("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
        kingMove.makeMove(MoveValidator.parseMove(kingMove, "e1d1"));
        kingMove.makeMove(MoveValidator.parseMove(kingMove, "e8d8"));
        kingMove.makeMove(MoveValidator.parseMove(kingMove, "d1e1"));
        kingMove.makeMove(MoveValidator.parseMove(kingMove, "d8e8"));
        assertEquals(0, kingMove.getCastlingRights(), "All castling rights stay lost after king moves");
    }

    private static void testEnPassantAndExpiration() {
        ChessBoard board = new ChessBoard("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1");
        board.makeMove(MoveValidator.parseMove(board, "d7d5"));
        assertEquals(Move.algebraicToSquare("d6"), board.getEnPassantSquare(), "EP target set to d6");

        Move ep = MoveValidator.parseMove(board, "e5d6");
        assertNotNull(ep, "En passant capture legal immediately");
        assertTrue(ep.isEnPassant(), "Move flagged as en passant");
        board.makeMove(ep);
        assertEquals(Piece.WHITE_PAWN, board.getPiece(Move.algebraicToSquare("d6")), "White pawn moved to d6");
        assertNull(board.getPiece(Move.algebraicToSquare("d5")), "Captured Black pawn removed from d5");

        // Test expiration after 1 move
        board.undoMove();
        board.makeMove(MoveValidator.parseMove(board, "e1d1"));
        board.makeMove(MoveValidator.parseMove(board, "e8d8"));
        assertNull(MoveValidator.parseMove(board, "e5d6"), "En passant expired after one turn");
    }

    private static void testEnPassantHorizontalPin() {
        // White king on a5, White pawn on d5, Black pawn jumps e7->e5, Black rook on h5
        ChessBoard board = new ChessBoard("4k3/4p3/8/K2P3r/8/8/8/8 b - - 0 1");
        board.makeMove(MoveValidator.parseMove(board, "e7e5"));
        assertNull(MoveValidator.parseMove(board, "d5e6"),
                "En passant must be illegal when it exposes king to horizontal rook check");
    }

    private static void testAllFourPromotionsQuietAndCapture() {
        ChessBoard quietPromo = new ChessBoard("4k3/P7/8/8/8/8/8/4K3 w - - 0 1");
        assertNull(MoveValidator.parseMove(quietPromo, "a7a8"), "Promotion without piece suffix rejected");

        String[] suffixes = {"q", "r", "b", "n"};
        Piece[] expectedWhite = {Piece.WHITE_QUEEN, Piece.WHITE_ROOK, Piece.WHITE_BISHOP, Piece.WHITE_KNIGHT};
        for (int i = 0; i < suffixes.length; i++) {
            Move m = MoveValidator.parseMove(quietPromo, "a7a8" + suffixes[i]);
            assertNotNull(m, "Quiet promotion " + suffixes[i] + " legal");
            assertTrue(m.isPromotion(), "Flagged as promotion");
            quietPromo.makeMove(m);
            assertEquals(expectedWhite[i], quietPromo.getPiece(Move.algebraicToSquare("a8")),
                    "Promoted piece on a8 matches " + suffixes[i]);
            quietPromo.undoMove();
        }

        ChessBoard capturePromo = new ChessBoard("1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1");
        for (int i = 0; i < suffixes.length; i++) {
            Move m = MoveValidator.parseMove(capturePromo, "a7b8" + suffixes[i]);
            assertNotNull(m, "Capture promotion " + suffixes[i] + " legal");
            assertTrue(m.isCapture() && m.isPromotion(), "Flagged as capture and promotion");
            capturePromo.makeMove(m);
            assertEquals(expectedWhite[i], capturePromo.getPiece(Move.algebraicToSquare("b8")),
                    "Capture promoted piece on b8 matches " + suffixes[i]);
            capturePromo.undoMove();
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " | expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertEquals(int expected, int actual, String message) {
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

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
