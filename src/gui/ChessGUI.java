package gui;

import chess.ChessAI;
import chess.ChessBoard;
import chess.GameManager;
import chess.Move;
import chess.Piece;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Main Swing window integrating the graphical chessboard and sidebar with the Core Java chess engine.
 */
public final class ChessGUI extends JFrame {
    private ChessBoard board;
    private GameManager manager;
    private final ChessAI ai;

    private final BoardPanel boardPanel;
    private final SidePanel sidePanel;

    private final List<Move> playedMoves = new ArrayList<>();
    private final List<String> sanHistory = new ArrayList<>();

    private int selectedSquare = -1;
    private List<Move> legalMovesFromSelected = List.of();
    private boolean aiThinking = false;
    private long gameGeneration = 0L;

    public ChessGUI() {
        super("Chess Engine Prototype • Core Java Swing");
        this.board = new ChessBoard();
        this.manager = new GameManager(board);

        SidePanel.Difficulty defaultDiff = SidePanel.Difficulty.MASTER;
        this.ai = new ChessAI(defaultDiff.getDepth(), defaultDiff.getTimeLimitMs());

        this.boardPanel = new BoardPanel(board);
        this.sidePanel = new SidePanel();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(780, 560));

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Theme.BG_NAVY);
        root.add(boardPanel, BorderLayout.CENTER);
        root.add(sidePanel, BorderLayout.EAST);
        setContentPane(root);

        wireEvents();
        refreshUi();

        pack();
        setSize(1020, 700);
        setLocationRelativeTo(null);
    }

    private void wireEvents() {
        boardPanel.setOnSquareClick(this::handleSquareClick);

        sidePanel.onNewGame(() -> resetGame(true, "New game started • AI Ready"));
        sidePanel.onRestart(() -> resetGame(false, "Game restarted • AI Ready"));
        sidePanel.onUndo(this::handleUndo);
        sidePanel.onClaimDraw(this::handleClaimDraw);
        sidePanel.onExit(() -> {
            dispose();
            System.exit(0);
        });
        sidePanel.onDifficultyChange(diff -> {
            if (diff != null) {
                ai.setMaxDepth(diff.getDepth());
                ai.setTimeLimitMs(diff.getTimeLimitMs());
                if (!aiThinking) {
                    sidePanel.setAiSummary("Difficulty: " + diff.name()
                            + " (Depth " + diff.getDepth() + ")");
                }
            }
        });
    }

    private void handleSquareClick(int sq) {
        if (aiThinking || manager.isGameOver() || board.getSideToMove() != Piece.Color.WHITE) {
            return;
        }

        if (selectedSquare != -1) {
            if (sq == selectedSquare) {
                clearSelection();
                return;
            }

            List<Move> matchingMoves = new ArrayList<>();
            for (Move move : legalMovesFromSelected) {
                if (move.getToSquare() == sq) {
                    matchingMoves.add(move);
                }
            }

            if (!matchingMoves.isEmpty()) {
                Move chosenMove = resolveMoveChoice(matchingMoves);
                if (chosenMove == null) {
                    return;
                }
                clearSelection();
                applyMoveAndRecord(chosenMove);
                refreshUi();

                if (manager.isGameOver()) {
                    showGameOverDialog(manager.getStatus());
                } else {
                    startAiTurn();
                }
                return;
            }
        }

        Piece clicked = board.getPiece(sq);
        if (clicked != null && clicked.getColor() == Piece.Color.WHITE) {
            List<Move> fromSquare = new ArrayList<>();
            for (Move move : manager.getLegalMoves()) {
                if (move.getFromSquare() == sq) {
                    fromSquare.add(move);
                }
            }
            selectedSquare = sq;
            legalMovesFromSelected = fromSquare;
            boardPanel.setSelection(selectedSquare, legalMovesFromSelected);
        } else {
            clearSelection();
        }
    }

    private Move resolveMoveChoice(List<Move> matchingMoves) {
        if (matchingMoves.size() == 1) {
            return matchingMoves.get(0);
        }
        Piece promoChoice = PromotionDialog.showDialog(this, Piece.Color.WHITE);
        if (promoChoice == null) {
            return null;
        }
        for (Move move : matchingMoves) {
            if (move.getPromotionPiece() == promoChoice) {
                return move;
            }
        }
        return matchingMoves.get(0);
    }

    private void applyMoveAndRecord(Move move) {
        List<Move> legalBefore = manager.getLegalMoves();
        manager.playMove(move);
        String san = NotationFormatter.toSan(legalBefore, board, move);
        playedMoves.add(move);
        sanHistory.add(san);
    }

    private void startAiTurn() {
        aiThinking = true;
        boardPanel.setInteractionEnabled(false);
        refreshUi();

        final long epoch = this.gameGeneration;
        final ChessBoard searchBoard = this.board;
        final GameManager searchManager = this.manager;

        SwingWorker<Move, Void> worker = new SwingWorker<>() {
            @Override
            protected Move doInBackground() {
                return ai.chooseBestMove(searchBoard);
            }

            @Override
            protected void done() {
                if (epoch != gameGeneration) {
                    return;
                }
                aiThinking = false;
                boardPanel.setInteractionEnabled(true);

                Move aiMove = null;
                try {
                    aiMove = get();
                } catch (InterruptedException | ExecutionException ex) {
                    Thread.currentThread().interrupt();
                    sidePanel.setAiSummary("AI search error: " + ex.getMessage());
                }

                if (aiMove != null && !searchManager.isGameOver()) {
                    applyMoveAndRecord(aiMove);
                    String lastSan = sanHistory.get(sanHistory.size() - 1);
                    String summary = String.format("AI played %s (%s) • Depth %d • %,d nodes%s",
                            lastSan,
                            aiMove.toUci(),
                            ai.getLastDepthReached(),
                            ai.getLastNodesSearched(),
                            ai.wasLastSearchTimedOut() ? " (time cap)" : "");
                    sidePanel.setAiSummary(summary);
                }

                refreshUi();
                if (searchManager.isGameOver()) {
                    showGameOverDialog(searchManager.getStatus());
                }
            }
        };
        worker.execute();
    }

    private void handleUndo() {
        if (aiThinking || board.getMoveHistorySize() == 0) {
            return;
        }
        int undone = manager.undoPlayerTurn();
        for (int i = 0; i < undone; i++) {
            if (!playedMoves.isEmpty()) {
                playedMoves.remove(playedMoves.size() - 1);
            }
            if (!sanHistory.isEmpty()) {
                sanHistory.remove(sanHistory.size() - 1);
            }
        }
        clearSelection();
        ai.clearCache();
        sidePanel.setAiSummary("Undid " + undone + " half-move(s)");
        refreshUi();
    }

    private void handleClaimDraw() {
        if (aiThinking) {
            return;
        }
        if (manager.claimDraw()) {
            clearSelection();
            refreshUi();
            showGameOverDialog(manager.getStatus());
        }
    }

    private void resetGame(boolean clearCache, String statusMessage) {
        gameGeneration++;
        aiThinking = false;
        board = new ChessBoard();
        manager = new GameManager(board);
        if (clearCache) {
            ai.clearCache();
        }
        playedMoves.clear();
        sanHistory.clear();
        selectedSquare = -1;
        legalMovesFromSelected = List.of();

        boardPanel.setBoard(board);
        boardPanel.setInteractionEnabled(true);
        sidePanel.setAiSummary(statusMessage);
        refreshUi();
    }

    private void clearSelection() {
        selectedSquare = -1;
        legalMovesFromSelected = List.of();
        boardPanel.setSelection(-1, List.of());
    }

    private void refreshUi() {
        GameManager.GameStatus status = manager.getStatus();
        boolean canUndo = !aiThinking && board.getMoveHistorySize() > 0;
        boolean canClaim = !aiThinking && manager.canClaimDraw();

        sidePanel.updateTurnAndStatus(status, board.getSideToMove(), aiThinking, canClaim, canUndo);
        sidePanel.updateMoveHistory(sanHistory);
        updateCapturedTrays();
        boardPanel.repaint();
    }

    private void updateCapturedTrays() {
        List<Piece> capturedByWhite = new ArrayList<>();
        List<Piece> capturedByBlack = new ArrayList<>();
        for (Move move : playedMoves) {
            Piece captured = move.getCapturedPiece();
            if (captured != null) {
                if (move.getMovedPiece().isWhite()) {
                    capturedByWhite.add(captured);
                } else {
                    capturedByBlack.add(captured);
                }
            }
        }
        sidePanel.updateCapturedPieces(capturedByWhite, capturedByBlack);
    }

    private void showGameOverDialog(GameManager.GameStatus status) {
        String title = "Game Over";
        String message = switch (status) {
            case CHECKMATE -> {
                Piece.Color winner = board.getSideToMove().opposite();
                yield "Checkmate! " + (winner == Piece.Color.WHITE ? "White (You)" : "Black (AI)") + " wins!";
            }
            case STALEMATE -> "Draw by Stalemate! Neither side has any legal moves.";
            case DRAW_FIVEFOLD_REPETITION -> "Automatic Draw by Fivefold Repetition!";
            case DRAW_SEVENTY_FIVE_MOVE -> "Automatic Draw by Seventy-Five-Move Rule!";
            case DRAW_INSUFFICIENT_MATERIAL -> "Automatic Draw by Insufficient Material!";
            case DRAW_CLAIMED_THREEFOLD -> "Draw Claimed by Threefold Repetition!";
            case DRAW_CLAIMED_FIFTY_MOVE -> "Draw Claimed by Fifty-Move Rule!";
            default -> "Game Over";
        };
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ChessGUI gui = new ChessGUI();
            gui.setVisible(true);
        });
    }
}
