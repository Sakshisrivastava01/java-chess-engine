package chess;

import java.util.Comparator;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * Console interface for playing White against the Core Java Chess AI (Black).
 */
public final class Main {
    private static final int DEFAULT_DEPTH = 5;
    private static final long DEFAULT_TIME_LIMIT_MS = 3000L;

    public static void main(String[] args) {
        ChessBoard board = new ChessBoard();
        GameManager manager = new GameManager(board);
        ChessAI ai = new ChessAI(DEFAULT_DEPTH, DEFAULT_TIME_LIMIT_MS);

        System.out.println("CHESS ENGINE PROTOTYPE");
        System.out.println("You are White. AI is Black.");
        System.out.println("Type 'help' for supported commands.");
        System.out.println();
        System.out.println(board.toBoardString());

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                GameManager.GameStatus status = manager.getStatus();
                if (manager.isGameOver()) {
                    announceGameOver(status, board.getSideToMove());
                    break;
                }
                if (status == GameManager.GameStatus.CHECK) {
                    System.out.println("Check!");
                }
                if (manager.canClaimDraw()) {
                    System.out.println("Draw is claimable (threefold repetition or fifty-move rule). Type 'claim' to claim.");
                }

                System.out.print("Your move: ");
                if (!scanner.hasNextLine()) {
                    break;
                }
                String input = scanner.nextLine().trim();
                if (input.isEmpty()) {
                    continue;
                }

                String cmd = input.toLowerCase();
                switch (cmd) {
                    case "quit", "exit" -> {
                        System.out.println("Exiting game. Goodbye!");
                        return;
                    }
                    case "help" -> printHelp();
                    case "board" -> System.out.println(board.toBoardString());
                    case "moves" -> printLegalMoves(manager.getLegalMoves());
                    case "undo" -> {
                        int undone = manager.undoPlayerTurn();
                        if (undone == 0) {
                            System.out.println("No moves to undo.");
                        } else {
                            System.out.println("Undid " + undone + " half-move(s).");
                            System.out.println(board.toBoardString());
                        }
                    }
                    case "claim" -> {
                        if (manager.claimDraw()) {
                            announceGameOver(manager.getStatus(), board.getSideToMove());
                            return;
                        } else {
                            System.out.println("No draw condition can currently be claimed.");
                        }
                    }
                    default -> {
                        if (!manager.tryPlayUciMove(cmd)) {
                            System.out.println("Invalid or illegal move: '" + input + "'. Type 'moves' to list legal moves.");
                            if (cmd.length() == 4 && MoveValidator.parseMove(board, cmd + "q") != null) {
                                System.out.println("Hint: specify promotion piece, e.g. '" + cmd + "q' (q/r/b/n).");
                            }
                            continue;
                        }

                        System.out.println();
                        System.out.println(board.toBoardString());

                        GameManager.GameStatus afterHuman = manager.getStatus();
                        if (manager.isGameOver()) {
                            announceGameOver(afterHuman, board.getSideToMove());
                            return;
                        }
                        if (afterHuman == GameManager.GameStatus.CHECK) {
                            System.out.println("Check!");
                        }

                        System.out.println("AI is thinking...");
                        Move aiMove = ai.chooseBestMove(board);
                        if (aiMove == null) {
                            announceGameOver(manager.getStatus(), board.getSideToMove());
                            return;
                        }
                        manager.playMove(aiMove);
                        System.out.printf("AI plays: %s (depth %d, %,d nodes)%n%n",
                                aiMove.toUci(),
                                ai.getLastDepthReached(),
                                ai.getLastNodesSearched());
                        System.out.println(board.toBoardString());

                        GameManager.GameStatus afterAi = manager.getStatus();
                        if (manager.isGameOver()) {
                            announceGameOver(afterAi, board.getSideToMove());
                            return;
                        }
                    }
                }
            }
        }
    }

    private static void printHelp() {
        System.out.println("Supported commands:");
        System.out.println("  e2e4   : Play a move in coordinate notation.");
        System.out.println("  e7e8q  : Promote a pawn (q=queen, r=rook, b=bishop, n=knight).");
        System.out.println("  moves  : Display all legal moves in the current position.");
        System.out.println("  undo   : Undo the previous human and AI moves.");
        System.out.println("  board  : Display the current board.");
        System.out.println("  claim  : Claim a valid draw (threefold repetition or 50-move rule).");
        System.out.println("  help   : Show this help message.");
        System.out.println("  quit   : Exit the game.");
    }

    private static void printLegalMoves(List<Move> moves) {
        String formatted = moves.stream()
                .map(Move::toUci)
                .sorted(Comparator.naturalOrder())
                .collect(Collectors.joining(", "));
        System.out.println("Legal moves (" + moves.size() + "): " + formatted);
    }

    private static void announceGameOver(GameManager.GameStatus status, Piece.Color sideToMove) {
        switch (status) {
            case CHECKMATE -> {
                Piece.Color winner = sideToMove.opposite();
                System.out.println("Checkmate! " + (winner == Piece.Color.WHITE ? "White" : "Black") + " wins!");
            }
            case STALEMATE -> System.out.println("Draw by stalemate!");
            case DRAW_FIVEFOLD_REPETITION -> System.out.println("Automatic draw by fivefold repetition!");
            case DRAW_SEVENTY_FIVE_MOVE -> System.out.println("Automatic draw by seventy-five-move rule!");
            case DRAW_INSUFFICIENT_MATERIAL -> System.out.println("Automatic draw by insufficient material!");
            case DRAW_CLAIMED_THREEFOLD -> System.out.println("Draw claimed by threefold repetition!");
            case DRAW_CLAIMED_FIFTY_MOVE -> System.out.println("Draw claimed by fifty-move rule!");
            default -> {
            }
        }
    }
}
