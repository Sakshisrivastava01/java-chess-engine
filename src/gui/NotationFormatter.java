package gui;

import chess.ChessBoard;
import chess.Move;
import chess.MoveGenerator;
import chess.MoveValidator;
import chess.Piece;

import java.util.List;

/**
 * Formats chess moves into Standard Algebraic Notation (SAN) for the move history panel.
 */
public final class NotationFormatter {
    private NotationFormatter() {
    }

    /**
     * Formats {@code move} into SAN given the legal moves before the move and the board state after the move.
     */
    public static String toSan(List<Move> legalMovesBefore, ChessBoard boardAfterMove, Move move) {
        StringBuilder sb = new StringBuilder();

        if (move.isCastling()) {
            int toFile = move.getToSquare() & 7;
            sb.append(toFile == 6 ? "O-O" : "O-O-O");
        } else {
            Piece moved = move.getMovedPiece();
            int from = move.getFromSquare();
            int to = move.getToSquare();
            String dest = Move.squareToAlgebraic(to);

            if (moved.getType() == Piece.Type.PAWN) {
                if (move.isCapture()) {
                    sb.append((char) ('a' + (from & 7))).append('x');
                }
                sb.append(dest);
                if (move.isPromotion()) {
                    sb.append('=').append(pieceLetter(move.getPromotionPiece().getType()));
                }
            } else {
                sb.append(pieceLetter(moved.getType()));
                appendDisambiguation(sb, legalMovesBefore, move);
                if (move.isCapture()) {
                    sb.append('x');
                }
                sb.append(dest);
            }
        }

        boolean inCheck = MoveGenerator.isInCheck(boardAfterMove, boardAfterMove.getSideToMove());
        if (inCheck) {
            boolean checkmate = MoveValidator.generateLegalMoves(boardAfterMove).isEmpty();
            sb.append(checkmate ? '#' : '+');
        }

        return sb.toString();
    }

    private static void appendDisambiguation(StringBuilder sb, List<Move> legalMovesBefore, Move move) {
        int fromFile = move.getFromSquare() & 7;
        int fromRank = move.getFromSquare() >>> 3;
        boolean sameDestination = false;
        boolean sameFile = false;
        boolean sameRank = false;

        for (Move candidate : legalMovesBefore) {
            if (candidate.getFromSquare() == move.getFromSquare()) {
                continue;
            }
            if (candidate.getMovedPiece() == move.getMovedPiece()
                    && candidate.getToSquare() == move.getToSquare()) {
                sameDestination = true;
                if ((candidate.getFromSquare() & 7) == fromFile) {
                    sameFile = true;
                }
                if ((candidate.getFromSquare() >>> 3) == fromRank) {
                    sameRank = true;
                }
            }
        }

        if (!sameDestination) {
            return;
        }
        if (!sameFile) {
            sb.append((char) ('a' + fromFile));
        } else if (!sameRank) {
            sb.append((char) ('1' + fromRank));
        } else {
            sb.append((char) ('a' + fromFile)).append((char) ('1' + fromRank));
        }
    }

    private static char pieceLetter(Piece.Type type) {
        return switch (type) {
            case PAWN -> 'P';
            case KNIGHT -> 'N';
            case BISHOP -> 'B';
            case ROOK -> 'R';
            case QUEEN -> 'Q';
            case KING -> 'K';
        };
    }
}
