package chess;

/**
 * Represents chess piece colors, types, and combined pieces.
 */
public enum Piece {
    WHITE_PAWN(Color.WHITE, Type.PAWN, 'P', 100),
    WHITE_KNIGHT(Color.WHITE, Type.KNIGHT, 'N', 320),
    WHITE_BISHOP(Color.WHITE, Type.BISHOP, 'B', 330),
    WHITE_ROOK(Color.WHITE, Type.ROOK, 'R', 500),
    WHITE_QUEEN(Color.WHITE, Type.QUEEN, 'Q', 900),
    WHITE_KING(Color.WHITE, Type.KING, 'K', 20000),

    BLACK_PAWN(Color.BLACK, Type.PAWN, 'p', 100),
    BLACK_KNIGHT(Color.BLACK, Type.KNIGHT, 'n', 320),
    BLACK_BISHOP(Color.BLACK, Type.BISHOP, 'b', 330),
    BLACK_ROOK(Color.BLACK, Type.ROOK, 'r', 500),
    BLACK_QUEEN(Color.BLACK, Type.QUEEN, 'q', 900),
    BLACK_KING(Color.BLACK, Type.KING, 'k', 20000);

    public enum Color {
        WHITE,
        BLACK;

        public Color opposite() {
            return this == WHITE ? BLACK : WHITE;
        }
    }

    public enum Type {
        PAWN,
        KNIGHT,
        BISHOP,
        ROOK,
        QUEEN,
        KING
    }

    private final Color color;
    private final Type type;
    private final char fenChar;
    private final int value;

    Piece(Color color, Type type, char fenChar, int value) {
        this.color = color;
        this.type = type;
        this.fenChar = fenChar;
        this.value = value;
    }

    public Color getColor() {
        return color;
    }

    public Type getType() {
        return type;
    }

    public char getFenChar() {
        return fenChar;
    }

    public int getValue() {
        return value;
    }

    public boolean isWhite() {
        return color == Color.WHITE;
    }

    public boolean isColor(Color targetColor) {
        return color == targetColor;
    }

    public static Piece of(Color color, Type type) {
        return switch (color) {
            case WHITE -> switch (type) {
                case PAWN -> WHITE_PAWN;
                case KNIGHT -> WHITE_KNIGHT;
                case BISHOP -> WHITE_BISHOP;
                case ROOK -> WHITE_ROOK;
                case QUEEN -> WHITE_QUEEN;
                case KING -> WHITE_KING;
            };
            case BLACK -> switch (type) {
                case PAWN -> BLACK_PAWN;
                case KNIGHT -> BLACK_KNIGHT;
                case BISHOP -> BLACK_BISHOP;
                case ROOK -> BLACK_ROOK;
                case QUEEN -> BLACK_QUEEN;
                case KING -> BLACK_KING;
            };
        };
    }

    public static Piece fromFenChar(char c) {
        for (Piece piece : values()) {
            if (piece.fenChar == c) {
                return piece;
            }
        }
        throw new IllegalArgumentException("Invalid FEN piece character: " + c);
    }
}
