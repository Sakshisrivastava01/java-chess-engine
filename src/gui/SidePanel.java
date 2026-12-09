package gui;

import chess.GameManager;
import chess.Piece;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;

/**
 * Right-hand control and status sidebar containing turn status, AI thinking indicator,
 * difficulty selector, captured piece trays, algebraic move history, and action buttons.
 */
public final class SidePanel extends JPanel {
    public enum Difficulty {
        EASY("Easy (Depth 2, 0.5s)", 2, 500L),
        MEDIUM("Medium (Depth 3, 1.5s)", 3, 1500L),
        HARD("Hard (Depth 4, 2.5s)", 4, 2500L),
        MASTER("Master (Depth 5, 3.5s)", 5, 3500L),
        GRANDMASTER("Grandmaster (Depth 6, 5.0s)", 6, 5000L);

        private final String label;
        private final int depth;
        private final long timeLimitMs;

        Difficulty(String label, int depth, long timeLimitMs) {
            this.label = label;
            this.depth = depth;
            this.timeLimitMs = timeLimitMs;
        }

        public int getDepth() {
            return depth;
        }

        public long getTimeLimitMs() {
            return timeLimitMs;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final JLabel turnBadge = new JLabel("White's Turn (You)", SwingConstants.CENTER);
    private final JLabel aiStatusLabel = new JLabel("AI Ready • Waiting for your move");
    private final JProgressBar aiProgressBar = new JProgressBar();
    private final JComboBox<Difficulty> difficultyCombo = new JComboBox<>(Difficulty.values());

    private final CapturedTray capturedByWhiteTray = new CapturedTray("Captured by White");
    private final CapturedTray capturedByBlackTray = new CapturedTray("Captured by Black");
    private final JTextArea moveHistoryArea = new JTextArea();
    private final JScrollPane moveHistoryScroll;

    private final JButton newGameButton = Theme.createAccentButton("New Game", Theme.ACCENT_GREEN, Theme.ACCENT_GREEN_HOVER);
    private final JButton undoButton = Theme.createAccentButton("Undo", Theme.ACCENT_BLUE, Theme.ACCENT_BLUE_HOVER);
    private final JButton restartButton = Theme.createAccentButton("Restart", Theme.ACCENT_PURPLE, Theme.ACCENT_PURPLE_HOVER);
    private final JButton exitButton = Theme.createAccentButton("Exit", Theme.ACCENT_RED, Theme.ACCENT_RED_HOVER);
    private final JButton claimDrawButton = Theme.createAccentButton("Claim Draw", Theme.ACCENT_AMBER, Theme.ACCENT_AMBER.darker());

    public SidePanel() {
        setBackground(Theme.BG_NAVY);
        setPreferredSize(new Dimension(355, 640));
        setMinimumSize(new Dimension(310, 480));
        setBorder(BorderFactory.createEmptyBorder(14, 4, 14, 14));
        setLayout(new BorderLayout(0, 10));

        JPanel topStack = new JPanel();
        topStack.setOpaque(false);
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));
        topStack.add(buildStatusCard());
        topStack.add(Box.createVerticalStrut(10));
        topStack.add(buildDifficultyCard());
        topStack.add(Box.createVerticalStrut(10));
        topStack.add(buildCapturedCard());
        add(topStack, BorderLayout.NORTH);

        // Center: Move History
        JPanel historyCard = Theme.createCardPanel();
        historyCard.setLayout(new BorderLayout(0, 8));
        JLabel historyTitle = new JLabel("MOVE HISTORY");
        historyTitle.setFont(Theme.FONT_SUBTITLE);
        historyTitle.setForeground(Theme.ACCENT_BLUE);
        historyCard.add(historyTitle, BorderLayout.NORTH);

        moveHistoryArea.setEditable(false);
        moveHistoryArea.setBackground(Theme.SURFACE_DARK);
        moveHistoryArea.setForeground(Theme.TEXT_PRIMARY);
        moveHistoryArea.setFont(Theme.FONT_MONO);
        moveHistoryArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        moveHistoryArea.setLineWrap(false);

        moveHistoryScroll = new JScrollPane(moveHistoryArea);
        moveHistoryScroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER_MUTED, 1));
        moveHistoryScroll.getViewport().setBackground(Theme.SURFACE_DARK);
        historyCard.add(moveHistoryScroll, BorderLayout.CENTER);
        add(historyCard, BorderLayout.CENTER);

        // Bottom: Action Buttons
        add(buildButtonsCard(), BorderLayout.SOUTH);

        difficultyCombo.setSelectedItem(Difficulty.MASTER);
        claimDrawButton.setEnabled(false);
    }

    private JPanel buildStatusCard() {
        JPanel card = Theme.createCardPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel header = new JLabel("CHESS ENGINE PROTOTYPE");
        header.setFont(Theme.FONT_TITLE);
        header.setForeground(Theme.TEXT_PRIMARY);
        header.setAlignmentX(LEFT_ALIGNMENT);
        card.add(header);

        JLabel sub = new JLabel("Core Java • Alpha-Beta + Transposition Table");
        sub.setFont(Theme.FONT_BODY);
        sub.setForeground(Theme.TEXT_SECONDARY);
        sub.setAlignmentX(LEFT_ALIGNMENT);
        card.add(sub);
        card.add(Box.createVerticalStrut(10));

        turnBadge.setOpaque(true);
        turnBadge.setBackground(Theme.ACCENT_GREEN);
        turnBadge.setForeground(Theme.TEXT_PRIMARY);
        turnBadge.setFont(Theme.FONT_SUBTITLE);
        turnBadge.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
        turnBadge.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        turnBadge.setAlignmentX(LEFT_ALIGNMENT);
        card.add(turnBadge);
        card.add(Box.createVerticalStrut(8));

        aiStatusLabel.setFont(Theme.FONT_BODY);
        aiStatusLabel.setForeground(Theme.TEXT_SECONDARY);
        aiStatusLabel.setAlignmentX(LEFT_ALIGNMENT);
        card.add(aiStatusLabel);
        card.add(Box.createVerticalStrut(6));

        aiProgressBar.setIndeterminate(false);
        aiProgressBar.setValue(0);
        aiProgressBar.setPreferredSize(new Dimension(200, 6));
        aiProgressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
        aiProgressBar.setBackground(Theme.SURFACE_DARK);
        aiProgressBar.setForeground(Theme.ACCENT_PURPLE);
        aiProgressBar.setBorderPainted(false);
        aiProgressBar.setAlignmentX(LEFT_ALIGNMENT);
        card.add(aiProgressBar);

        return card;
    }

    private JPanel buildDifficultyCard() {
        JPanel card = Theme.createCardPanel();
        card.setLayout(new BorderLayout(10, 6));

        JLabel label = new JLabel("AI DIFFICULTY");
        label.setFont(Theme.FONT_SUBTITLE);
        label.setForeground(Theme.ACCENT_PURPLE);
        card.add(label, BorderLayout.NORTH);

        difficultyCombo.setBackground(Theme.SURFACE_DARK);
        difficultyCombo.setForeground(Theme.TEXT_PRIMARY);
        difficultyCombo.setFont(Theme.FONT_BODY);
        difficultyCombo.setFocusable(false);
        difficultyCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JLabel labelComp = (JLabel) super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                labelComp.setBackground(isSelected ? Theme.ACCENT_PURPLE : Theme.SURFACE_DARK);
                labelComp.setForeground(Theme.TEXT_PRIMARY);
                labelComp.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                return labelComp;
            }
        });
        card.add(difficultyCombo, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildCapturedCard() {
        JPanel card = Theme.createCardPanel();
        card.setLayout(new GridLayout(2, 1, 0, 8));
        card.add(capturedByWhiteTray);
        card.add(capturedByBlackTray);
        return card;
    }

    private JPanel buildButtonsCard() {
        JPanel card = Theme.createCardPanel();
        card.setLayout(new BorderLayout(0, 8));

        JPanel grid = new JPanel(new GridLayout(2, 2, 8, 8));
        grid.setOpaque(false);
        grid.add(newGameButton);
        grid.add(undoButton);
        grid.add(restartButton);
        grid.add(exitButton);

        card.add(grid, BorderLayout.CENTER);

        JPanel claimRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        claimRow.setOpaque(false);
        claimDrawButton.setPreferredSize(new Dimension(280, 32));
        claimRow.add(claimDrawButton);
        card.add(claimRow, BorderLayout.SOUTH);

        return card;
    }

    public void updateTurnAndStatus(
            GameManager.GameStatus status,
            Piece.Color sideToMove,
            boolean aiThinking,
            boolean canClaimDraw,
            boolean canUndo) {
        if (aiThinking) {
            turnBadge.setText("Black's Turn (AI)");
            turnBadge.setBackground(Theme.ACCENT_PURPLE);
            aiStatusLabel.setText("AI is thinking...");
            aiStatusLabel.setForeground(Theme.TEXT_PRIMARY);
            aiProgressBar.setIndeterminate(true);
            undoButton.setEnabled(false);
            claimDrawButton.setEnabled(false);
            difficultyCombo.setEnabled(false);
            return;
        }

        aiProgressBar.setIndeterminate(false);
        aiProgressBar.setValue(0);
        difficultyCombo.setEnabled(true);
        undoButton.setEnabled(canUndo);
        claimDrawButton.setEnabled(canClaimDraw);

        switch (status) {
            case CHECK -> {
                turnBadge.setText((sideToMove == Piece.Color.WHITE ? "White's Turn (You)" : "Black's Turn (AI)") + " • CHECK!");
                turnBadge.setBackground(Theme.ACCENT_RED);
            }
            case CHECKMATE -> {
                String winner = sideToMove.opposite() == Piece.Color.WHITE ? "White Wins!" : "Black (AI) Wins!";
                turnBadge.setText("Checkmate • " + winner);
                turnBadge.setBackground(Theme.ACCENT_RED);
            }
            case STALEMATE -> {
                turnBadge.setText("Draw • Stalemate");
                turnBadge.setBackground(Theme.ACCENT_AMBER);
            }
            case DRAW_FIVEFOLD_REPETITION, DRAW_CLAIMED_THREEFOLD -> {
                turnBadge.setText("Draw • Repetition");
                turnBadge.setBackground(Theme.ACCENT_AMBER);
            }
            case DRAW_SEVENTY_FIVE_MOVE, DRAW_CLAIMED_FIFTY_MOVE -> {
                turnBadge.setText("Draw • Move Rule");
                turnBadge.setBackground(Theme.ACCENT_AMBER);
            }
            case DRAW_INSUFFICIENT_MATERIAL -> {
                turnBadge.setText("Draw • Insufficient Material");
                turnBadge.setBackground(Theme.ACCENT_AMBER);
            }
            default -> {
                if (sideToMove == Piece.Color.WHITE) {
                    turnBadge.setText("White's Turn (You)");
                    turnBadge.setBackground(Theme.ACCENT_GREEN);
                } else {
                    turnBadge.setText("Black's Turn (AI)");
                    turnBadge.setBackground(Theme.ACCENT_PURPLE);
                }
            }
        }
    }

    public void setAiSummary(String text) {
        aiStatusLabel.setText(text);
        aiStatusLabel.setForeground(Theme.TEXT_SECONDARY);
    }

    public void updateCapturedPieces(List<Piece> capturedByWhite, List<Piece> capturedByBlack) {
        int whiteScore = sumValues(capturedByWhite);
        int blackScore = sumValues(capturedByBlack);
        int whiteAdvantage = whiteScore - blackScore;

        capturedByWhiteTray.setPieces(capturedByWhite, whiteAdvantage > 0 ? "+" + (whiteAdvantage / 100) : "");
        capturedByBlackTray.setPieces(capturedByBlack, whiteAdvantage < 0 ? "+" + ((-whiteAdvantage) / 100) : "");
    }

    private static int sumValues(List<Piece> pieces) {
        int sum = 0;
        for (Piece p : pieces) {
            sum += p.getValue();
        }
        return sum;
    }

    public void updateMoveHistory(List<String> sanMoves) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sanMoves.size(); i += 2) {
            int moveNum = (i / 2) + 1;
            String whiteMove = sanMoves.get(i);
            String blackMove = (i + 1 < sanMoves.size()) ? sanMoves.get(i + 1) : "";
            sb.append(String.format("%3d. %-10s %s%n", moveNum, whiteMove, blackMove));
        }
        moveHistoryArea.setText(sb.toString());
        moveHistoryArea.setCaretPosition(moveHistoryArea.getDocument().getLength());
        if (moveHistoryScroll.getVerticalScrollBar() != null) {
            moveHistoryScroll.getVerticalScrollBar().setValue(
                    moveHistoryScroll.getVerticalScrollBar().getMaximum());
        }
    }

    public Difficulty getSelectedDifficulty() {
        return (Difficulty) difficultyCombo.getSelectedItem();
    }

    public void onNewGame(Runnable action) {
        newGameButton.addActionListener(e -> action.run());
    }

    public void onUndo(Runnable action) {
        undoButton.addActionListener(e -> action.run());
    }

    public void onRestart(Runnable action) {
        restartButton.addActionListener(e -> action.run());
    }

    public void onClaimDraw(Runnable action) {
        claimDrawButton.addActionListener(e -> action.run());
    }

    public void onExit(Runnable action) {
        exitButton.addActionListener(e -> action.run());
    }

    public void onDifficultyChange(Consumer<Difficulty> listener) {
        difficultyCombo.addActionListener(e -> listener.accept(getSelectedDifficulty()));
    }

    /**
     * Compact row displaying captured piece icons and material advantage badge.
     */
    private static final class CapturedTray extends JPanel {
        private final JLabel titleLabel;
        private final JLabel advantageLabel;
        private List<Piece> pieces = List.of();

        CapturedTray(String title) {
            setBackground(Theme.SURFACE_DARK);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Theme.BORDER_MUTED, 1),
                    BorderFactory.createEmptyBorder(6, 8, 6, 8)));
            setLayout(new BorderLayout(4, 2));
            setPreferredSize(new Dimension(280, 52));

            JPanel top = new JPanel(new BorderLayout());
            top.setOpaque(false);
            titleLabel = new JLabel(title);
            titleLabel.setFont(Theme.FONT_COORD);
            titleLabel.setForeground(Theme.TEXT_SECONDARY);
            top.add(titleLabel, BorderLayout.WEST);

            advantageLabel = new JLabel("");
            advantageLabel.setFont(Theme.FONT_COORD);
            advantageLabel.setForeground(Theme.ACCENT_GREEN);
            top.add(advantageLabel, BorderLayout.EAST);
            add(top, BorderLayout.NORTH);

            JPanel canvas = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    if (pieces.isEmpty()) {
                        g2.setFont(Theme.FONT_BODY);
                        g2.setColor(Theme.BORDER_MUTED);
                        g2.drawString("None", 2, 18);
                    } else {
                        int iconSize = 24;
                        int step = Math.min(22, Math.max(12, (getWidth() - iconSize) / Math.max(1, pieces.size())));
                        int x = 0;
                        for (Piece p : pieces) {
                            PieceRenderer.drawPiece(g2, p, x, 0, iconSize);
                            x += step;
                        }
                    }
                    g2.dispose();
                }
            };
            canvas.setOpaque(false);
            canvas.setPreferredSize(new Dimension(260, 26));
            add(canvas, BorderLayout.CENTER);
        }

        void setPieces(List<Piece> captured, String advantageText) {
            List<Piece> sorted = new ArrayList<>(captured);
            sorted.sort(Comparator.comparingInt(Piece::getValue).reversed());
            this.pieces = sorted;
            this.advantageLabel.setText(advantageText);
            repaint();
        }
    }
}
