package chess;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents the 8x8 chessboard, complete game state, make/undo history, and position repetition map.
 */
public final class ChessBoard {
    public static final String STARTING_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    public static final int CASTLE_WK = 1;
    public static final int CASTLE_WQ = 2;
    public static final int CASTLE_BK = 4;
    public static final int CASTLE_BQ = 8;

    private static final int[] CASTLING_MASK = new int[64];

    static {
        for (int i = 0; i < 64; i++) {
            CASTLING_MASK[i] = 0xF;
        }
        CASTLING_MASK[0] &= ~CASTLE_WQ;               // a1
        CASTLING_MASK[4] &= ~(CASTLE_WK | CASTLE_WQ); // e1
        CASTLING_MASK[7] &= ~CASTLE_WK;               // h1
        CASTLING_MASK[56] &= ~CASTLE_BQ;              // a8
        CASTLING_MASK[60] &= ~(CASTLE_BK | CASTLE_BQ);// e8
        CASTLING_MASK[63] &= ~CASTLE_BK;              // h8
    }

    private final Piece[] squares = new Piece[64];
    private final Deque<GameState> history = new ArrayDeque<>();
    private final Map<Long, Integer> repetitionCounts = new HashMap<>();

    private Piece.Color sideToMove = Piece.Color.WHITE;
    private int castlingRights;
    private int enPassantSquare = -1;
    private int halfmoveClock;
    private int fullmoveNumber = 1;

    private int whiteKingSquare = -1;
    private int blackKingSquare = -1;
    private long zobristHash;
    private int effectiveEpFile = -1;

    public ChessBoard() {
        loadFromFen(STARTING_FEN);
    }

    public ChessBoard(String fen) {
        loadFromFen(fen);
    }

    public void loadFromFen(String fen) {
        if (fen == null || fen.isBlank()) {
            throw new IllegalArgumentException("FEN string must not be empty");
        }
        String[] parts = fen.trim().split("\\s+");
        if (parts.length < 4) {
            throw new IllegalArgumentException("Invalid FEN format: " + fen);
        }

        for (int i = 0; i < 64; i++) {
            squares[i] = null;
        }
        history.clear();
        repetitionCounts.clear();
        whiteKingSquare = -1;
        blackKingSquare = -1;

        String[] ranks = parts[0].split("/");
        if (ranks.length != 8) {
            throw new IllegalArgumentException("Invalid FEN board layout: " + parts[0]);
        }

        for (int r = 0; r < 8; r++) {
            int rank = 7 - r;
            int file = 0;
            String rankStr = ranks[r];
            for (int i = 0; i < rankStr.length(); i++) {
                char c = rankStr.charAt(i);
                if (Character.isDigit(c)) {
                    file += c - '0';
                } else {
                    if (file >= 8) {
                        throw new IllegalArgumentException("FEN rank too long: " + rankStr);
                    }
                    Piece piece = Piece.fromFenChar(c);
                    int sq = rank * 8 + file;
                    squares[sq] = piece;
                    if (piece == Piece.WHITE_KING) {
                        whiteKingSquare = sq;
                    } else if (piece == Piece.BLACK_KING) {
                        blackKingSquare = sq;
                    }
                    file++;
                }
            }
            if (file != 8) {
                throw new IllegalArgumentException("FEN rank length mismatch: " + rankStr);
            }
        }

        if ("w".equals(parts[1])) {
            sideToMove = Piece.Color.WHITE;
        } else if ("b".equals(parts[1])) {
            sideToMove = Piece.Color.BLACK;
        } else {
            throw new IllegalArgumentException("Invalid FEN active color: " + parts[1]);
        }

        castlingRights = 0;
        String castlingPart = parts[2];
        if (!"-".equals(castlingPart)) {
            for (int i = 0; i < castlingPart.length(); i++) {
                switch (castlingPart.charAt(i)) {
                    case 'K' -> castlingRights |= CASTLE_WK;
                    case 'Q' -> castlingRights |= CASTLE_WQ;
                    case 'k' -> castlingRights |= CASTLE_BK;
                    case 'q' -> castlingRights |= CASTLE_BQ;
                    default -> throw new IllegalArgumentException("Invalid castling char: " + castlingPart.charAt(i));
                }
            }
        }

        String epPart = parts[3];
        if ("-".equals(epPart)) {
            enPassantSquare = -1;
        } else {
            enPassantSquare = Move.algebraicToSquare(epPart);
        }

        halfmoveClock = parts.length >= 5 ? Integer.parseInt(parts[4]) : 0;
        fullmoveNumber = parts.length >= 6 ? Integer.parseInt(parts[5]) : 1;

        effectiveEpFile = computeEffectiveEnPassantFile();
        zobristHash = ZobristHash.computeHash(this);
        repetitionCounts.put(zobristHash, 1);
    }

    public String toFen() {
        StringBuilder sb = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                Piece p = squares[rank * 8 + file];
                if (p == null) {
                    empty++;
                } else {
                    if (empty > 0) {
                        sb.append(empty);
                        empty = 0;
                    }
                    sb.append(p.getFenChar());
                }
            }
            if (empty > 0) {
                sb.append(empty);
            }
            if (rank > 0) {
                sb.append('/');
            }
        }

        sb.append(' ').append(sideToMove == Piece.Color.WHITE ? 'w' : 'b').append(' ');
        if (castlingRights == 0) {
            sb.append('-');
        } else {
            if ((castlingRights & CASTLE_WK) != 0) sb.append('K');
            if ((castlingRights & CASTLE_WQ) != 0) sb.append('Q');
            if ((castlingRights & CASTLE_BK) != 0) sb.append('k');
            if ((castlingRights & CASTLE_BQ) != 0) sb.append('q');
        }

        sb.append(' ').append(enPassantSquare == -1 ? "-" : Move.squareToAlgebraic(enPassantSquare));
        sb.append(' ').append(halfmoveClock);
        sb.append(' ').append(fullmoveNumber);
        return sb.toString();
    }

    public void makeMove(Move move) {
        int from = move.getFromSquare();
        int to = move.getToSquare();
        Piece movedPiece = move.getMovedPiece();

        int capturedSquare = -1;
        Piece capturedPiece = null;
        if (move.isEnPassant()) {
            capturedSquare = (sideToMove == Piece.Color.WHITE) ? (to - 8) : (to + 8);
            capturedPiece = squares[capturedSquare];
        } else if (squares[to] != null) {
            capturedSquare = to;
            capturedPiece = squares[to];
        }

        history.push(new GameState(
                castlingRights,
                enPassantSquare,
                halfmoveClock,
                fullmoveNumber,
                sideToMove,
                capturedPiece,
                capturedSquare,
                zobristHash,
                effectiveEpFile,
                move));

        zobristHash ^= ZobristHash.castlingKey(castlingRights);
        if (effectiveEpFile != -1) {
            zobristHash ^= ZobristHash.enPassantFileKey(effectiveEpFile);
        }

        zobristHash ^= ZobristHash.pieceKey(movedPiece, from);
        squares[from] = null;

        if (capturedPiece != null) {
            zobristHash ^= ZobristHash.pieceKey(capturedPiece, capturedSquare);
            squares[capturedSquare] = null;
        }

        Piece placedPiece = move.isPromotion() ? move.getPromotionPiece() : movedPiece;
        squares[to] = placedPiece;
        zobristHash ^= ZobristHash.pieceKey(placedPiece, to);

        if (movedPiece == Piece.WHITE_KING) {
            whiteKingSquare = to;
        } else if (movedPiece == Piece.BLACK_KING) {
            blackKingSquare = to;
        }

        if (move.isCastling()) {
            moveCastlingRook(to, false);
        }

        castlingRights &= CASTLING_MASK[from] & CASTLING_MASK[to];
        zobristHash ^= ZobristHash.castlingKey(castlingRights);

        if (movedPiece.getType() == Piece.Type.PAWN && Math.abs(to - from) == 16) {
            enPassantSquare = (from + to) >>> 1;
        } else {
            enPassantSquare = -1;
        }

        if (movedPiece.getType() == Piece.Type.PAWN || capturedPiece != null) {
            halfmoveClock = 0;
        } else {
            halfmoveClock++;
        }

        if (sideToMove == Piece.Color.BLACK) {
            fullmoveNumber++;
        }

        sideToMove = sideToMove.opposite();
        zobristHash ^= ZobristHash.sideToMoveKey();

        effectiveEpFile = computeEffectiveEnPassantFile();
        if (effectiveEpFile != -1) {
            zobristHash ^= ZobristHash.enPassantFileKey(effectiveEpFile);
        }

        repetitionCounts.merge(zobristHash, 1, Integer::sum);
    }

    public Move undoMove() {
        if (history.isEmpty()) {
            throw new IllegalStateException("No moves to undo");
        }

        int currentCount = repetitionCounts.getOrDefault(zobristHash, 0);
        if (currentCount <= 1) {
            repetitionCounts.remove(zobristHash);
        } else {
            repetitionCounts.put(zobristHash, currentCount - 1);
        }

        GameState prev = history.pop();
        Move move = prev.getMove();
        int from = move.getFromSquare();
        int to = move.getToSquare();
        Piece movedPiece = move.getMovedPiece();

        castlingRights = prev.getCastlingRights();
        enPassantSquare = prev.getEnPassantSquare();
        halfmoveClock = prev.getHalfmoveClock();
        fullmoveNumber = prev.getFullmoveNumber();
        sideToMove = prev.getSideToMove();
        zobristHash = prev.getZobristHash();
        effectiveEpFile = prev.getEffectiveEpFile();

        squares[from] = movedPiece;
        squares[to] = null;

        if (movedPiece == Piece.WHITE_KING) {
            whiteKingSquare = from;
        } else if (movedPiece == Piece.BLACK_KING) {
            blackKingSquare = from;
        }

        if (prev.getCapturedPiece() != null) {
            squares[prev.getCapturedSquare()] = prev.getCapturedPiece();
        }

        if (move.isCastling()) {
            moveCastlingRook(to, true);
        }

        return move;
    }

    private void moveCastlingRook(int kingToSquare, boolean undo) {
        int rookFrom;
        int rookTo;
        switch (kingToSquare) {
            case 6 -> { rookFrom = 7; rookTo = 5; }    // g1: h1 <-> f1
            case 2 -> { rookFrom = 0; rookTo = 3; }    // c1: a1 <-> d1
            case 62 -> { rookFrom = 63; rookTo = 61; } // g8: h8 <-> f8
            case 58 -> { rookFrom = 56; rookTo = 59; } // c8: a8 <-> d8
            default -> throw new IllegalArgumentException("Invalid castling destination: " + kingToSquare);
        }
        if (undo) {
            Piece rook = squares[rookTo];
            squares[rookFrom] = rook;
            squares[rookTo] = null;
        } else {
            Piece rook = squares[rookFrom];
            squares[rookTo] = rook;
            squares[rookFrom] = null;
            zobristHash ^= ZobristHash.pieceKey(rook, rookFrom);
            zobristHash ^= ZobristHash.pieceKey(rook, rookTo);
        }
    }

    private int computeEffectiveEnPassantFile() {
        if (enPassantSquare == -1) {
            return -1;
        }
        int epFile = enPassantSquare & 7;
        int epRank = enPassantSquare >>> 3;
        if (sideToMove == Piece.Color.WHITE && epRank == 5) {
            int pawnRankOffset = 4 * 8;
            if ((epFile > 0 && squares[pawnRankOffset + epFile - 1] == Piece.WHITE_PAWN)
                    || (epFile < 7 && squares[pawnRankOffset + epFile + 1] == Piece.WHITE_PAWN)) {
                return epFile;
            }
        } else if (sideToMove == Piece.Color.BLACK && epRank == 2) {
            int pawnRankOffset = 3 * 8;
            if ((epFile > 0 && squares[pawnRankOffset + epFile - 1] == Piece.BLACK_PAWN)
                    || (epFile < 7 && squares[pawnRankOffset + epFile + 1] == Piece.BLACK_PAWN)) {
                return epFile;
            }
        }
        return -1;
    }

    public Piece getPiece(int square) {
        return squares[square];
    }

    public Piece.Color getSideToMove() {
        return sideToMove;
    }

    public int getCastlingRights() {
        return castlingRights;
    }

    public int getEnPassantSquare() {
        return enPassantSquare;
    }

    public int getEffectiveEnPassantFile() {
        return effectiveEpFile;
    }

    public int getHalfmoveClock() {
        return halfmoveClock;
    }

    public int getFullmoveNumber() {
        return fullmoveNumber;
    }

    public int getKingSquare(Piece.Color color) {
        return color == Piece.Color.WHITE ? whiteKingSquare : blackKingSquare;
    }

    public long getZobristHash() {
        return zobristHash;
    }

    public int getRepetitionCount() {
        return repetitionCounts.getOrDefault(zobristHash, 1);
    }

    public int getMoveHistorySize() {
        return history.size();
    }

    public Move getLastMove() {
        GameState top = history.peek();
        return top == null ? null : top.getMove();
    }

    public String toBoardString() {
        StringBuilder sb = new StringBuilder();
        sb.append("  +-----------------+\n");
        for (int rank = 7; rank >= 0; rank--) {
            sb.append(rank + 1).append(" | ");
            for (int file = 0; file < 8; file++) {
                Piece p = squares[rank * 8 + file];
                sb.append(p == null ? '.' : p.getFenChar()).append(' ');
            }
            sb.append("|\n");
        }
        sb.append("  +-----------------+\n");
        sb.append("    a b c d e f g h\n");
        return sb.toString();
    }
}
