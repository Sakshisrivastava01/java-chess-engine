package chess;

import java.util.Objects;

/**
 * Represents a chess move, including special move flags and move-ordering score.
 */
public final class Move {
    private final int fromSquare;
    private final int toSquare;
    private final Piece movedPiece;
    private final Piece capturedPiece;
    private final Piece promotionPiece;
    private final boolean enPassant;
    private final boolean castling;
    private int score;

    public Move(int fromSquare, int toSquare, Piece movedPiece) {
        this(fromSquare, toSquare, movedPiece, null, null, false, false);
    }

    public Move(int fromSquare, int toSquare, Piece movedPiece, Piece capturedPiece) {
        this(fromSquare, toSquare, movedPiece, capturedPiece, null, false, false);
    }

    public Move(
            int fromSquare,
            int toSquare,
            Piece movedPiece,
            Piece capturedPiece,
            Piece promotionPiece,
            boolean enPassant,
            boolean castling) {
        this.fromSquare = fromSquare;
        this.toSquare = toSquare;
        this.movedPiece = Objects.requireNonNull(movedPiece, "movedPiece must not be null");
        this.capturedPiece = capturedPiece;
        this.promotionPiece = promotionPiece;
        this.enPassant = enPassant;
        this.castling = castling;
    }

    public int getFromSquare() {
        return fromSquare;
    }

    public int getToSquare() {
        return toSquare;
    }

    public Piece getMovedPiece() {
        return movedPiece;
    }

    public Piece getCapturedPiece() {
        return capturedPiece;
    }

    public Piece getPromotionPiece() {
        return promotionPiece;
    }

    public boolean isEnPassant() {
        return enPassant;
    }

    public boolean isCastling() {
        return castling;
    }

    public boolean isCapture() {
        return capturedPiece != null;
    }

    public boolean isPromotion() {
        return promotionPiece != null;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public String toUci() {
        String base = squareToAlgebraic(fromSquare) + squareToAlgebraic(toSquare);
        if (promotionPiece != null) {
            return base + Character.toLowerCase(promotionPiece.getFenChar());
        }
        return base;
    }

    public static String squareToAlgebraic(int square) {
        int file = square & 7;
        int rank = square >>> 3;
        return "" + (char) ('a' + file) + (char) ('1' + rank);
    }

    public static int algebraicToSquare(String algebraic) {
        if (algebraic == null || algebraic.length() != 2) {
            throw new IllegalArgumentException("Invalid square: " + algebraic);
        }
        char fileChar = algebraic.charAt(0);
        char rankChar = algebraic.charAt(1);
        if (fileChar < 'a' || fileChar > 'h' || rankChar < '1' || rankChar > '8') {
            throw new IllegalArgumentException("Invalid square: " + algebraic);
        }
        int file = fileChar - 'a';
        int rank = rankChar - '1';
        return rank * 8 + file;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Move other)) {
            return false;
        }
        return fromSquare == other.fromSquare
                && toSquare == other.toSquare
                && movedPiece == other.movedPiece
                && promotionPiece == other.promotionPiece
                && enPassant == other.enPassant
                && castling == other.castling;
    }

    @Override
    public int hashCode() {
        return Objects.hash(fromSquare, toSquare, movedPiece, promotionPiece, enPassant, castling);
    }

    @Override
    public String toString() {
        return toUci();
    }
}
