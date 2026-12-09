package gui;

import chess.ChessBoard;
import chess.Move;
import chess.MoveGenerator;
import chess.Piece;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import javax.swing.JPanel;

/**
 * Custom Swing panel that renders the 8x8 cream/dark-green chessboard, pieces,
 * selection/legal-move feedback, previous-move highlights, and check indicators.
 */
public final class BoardPanel extends JPanel {
    private static final int OUTER_PADDING = 14;

    private ChessBoard board;
    private int selectedSquare = -1;
    private int hoveredSquare = -1;
    private boolean interactionEnabled = true;
    private Map<Integer, Move> legalDestinations = Collections.emptyMap();
    private IntConsumer onSquareClick;

    public BoardPanel(ChessBoard board) {
        this.board = board;
        setBackground(Theme.BG_NAVY);
        setPreferredSize(new Dimension(620, 620));
        setMinimumSize(new Dimension(420, 420));

        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!interactionEnabled || onSquareClick == null) {
                    return;
                }
                int sq = pointToSquare(e.getX(), e.getY());
                if (sq != -1) {
                    onSquareClick.accept(sq);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int sq = interactionEnabled ? pointToSquare(e.getX(), e.getY()) : -1;
                if (sq != hoveredSquare) {
                    hoveredSquare = sq;
                    updateCursor();
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoveredSquare != -1) {
                    hoveredSquare = -1;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    public void setOnSquareClick(IntConsumer listener) {
        this.onSquareClick = listener;
    }

    public void setBoard(ChessBoard board) {
        this.board = board;
        this.selectedSquare = -1;
        this.legalDestinations = Collections.emptyMap();
        repaint();
    }

    public void setSelection(int selectedSquare, List<Move> legalMovesForPiece) {
        this.selectedSquare = selectedSquare;
        if (legalMovesForPiece == null || legalMovesForPiece.isEmpty()) {
            this.legalDestinations = Collections.emptyMap();
        } else {
            Map<Integer, Move> map = new HashMap<>();
            for (Move move : legalMovesForPiece) {
                map.putIfAbsent(move.getToSquare(), move);
            }
            this.legalDestinations = map;
        }
        updateCursor();
        repaint();
    }

    public void setInteractionEnabled(boolean enabled) {
        this.interactionEnabled = enabled;
        if (!enabled) {
            hoveredSquare = -1;
            setCursor(Cursor.getDefaultCursor());
        }
        repaint();
    }

    private void updateCursor() {
        if (!interactionEnabled || hoveredSquare == -1 || board == null) {
            setCursor(Cursor.getDefaultCursor());
            return;
        }
        Piece piece = board.getPiece(hoveredSquare);
        boolean selectable = piece != null && piece.getColor() == board.getSideToMove();
        boolean isLegalTarget = legalDestinations.containsKey(hoveredSquare);
        setCursor(Cursor.getPredefinedCursor((selectable || isLegalTarget)
                ? Cursor.HAND_CURSOR
                : Cursor.DEFAULT_CURSOR));
    }

    private BoardMetrics computeMetrics() {
        int availW = Math.max(0, getWidth() - OUTER_PADDING * 2);
        int availH = Math.max(0, getHeight() - OUTER_PADDING * 2);
        int squareSize = Math.max(24, Math.min(availW, availH) / 8);
        int boardPx = squareSize * 8;
        int originX = (getWidth() - boardPx) / 2;
        int originY = (getHeight() - boardPx) / 2;
        return new BoardMetrics(originX, originY, squareSize, boardPx);
    }

    private int pointToSquare(int px, int py) {
        BoardMetrics m = computeMetrics();
        if (px < m.originX || py < m.originY || px >= m.originX + m.boardPx || py >= m.originY + m.boardPx) {
            return -1;
        }
        int file = (px - m.originX) / m.squareSize;
        int displayRow = (py - m.originY) / m.squareSize;
        int rank = 7 - displayRow;
        if (file < 0 || file > 7 || rank < 0 || rank > 7) {
            return -1;
        }
        return rank * 8 + file;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (board == null) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        BoardMetrics m = computeMetrics();

        // Outer frame around chessboard
        int framePad = 8;
        g2.setColor(Theme.BOARD_FRAME);
        g2.fillRoundRect(m.originX - framePad, m.originY - framePad,
                m.boardPx + framePad * 2, m.boardPx + framePad * 2, 14, 14);
        g2.setColor(Theme.BORDER_MUTED);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(m.originX - framePad, m.originY - framePad,
                m.boardPx + framePad * 2, m.boardPx + framePad * 2, 14, 14);

        Move lastMove = board.getLastMove();
        int checkedKingSq = MoveGenerator.isInCheck(board, board.getSideToMove())
                ? board.getKingSquare(board.getSideToMove())
                : -1;

        for (int rank = 7; rank >= 0; rank--) {
            int displayRow = 7 - rank;
            for (int file = 0; file < 8; file++) {
                int sq = rank * 8 + file;
                int x = m.originX + file * m.squareSize;
                int y = m.originY + displayRow * m.squareSize;
                boolean isLight = ((rank + file) & 1) != 0;

                // Base square color (cream & dark green)
                Color base = isLight ? Theme.SQUARE_LIGHT : Theme.SQUARE_DARK;
                if (lastMove != null && (sq == lastMove.getFromSquare() || sq == lastMove.getToSquare())) {
                    base = isLight ? Theme.HIGHLIGHT_LAST_MOVE_LIGHT : Theme.HIGHLIGHT_LAST_MOVE_DARK;
                }
                g2.setColor(base);
                g2.fillRect(x, y, m.squareSize, m.squareSize);

                // Selected square tint
                if (sq == selectedSquare) {
                    g2.setColor(Theme.HIGHLIGHT_SELECTED);
                    g2.fillRect(x, y, m.squareSize, m.squareSize);
                    g2.setColor(Theme.ACCENT_BLUE);
                    g2.setStroke(new BasicStroke(3f));
                    g2.drawRect(x + 1, y + 1, m.squareSize - 3, m.squareSize - 3);
                }

                // King in check radial crimson glow
                if (sq == checkedKingSq) {
                    Point2D center = new Point2D.Float(x + m.squareSize / 2f, y + m.squareSize / 2f);
                    float radius = m.squareSize * 0.55f;
                    RadialGradientPaint checkGlow = new RadialGradientPaint(
                            center,
                            radius,
                            new float[]{0.0f, 0.7f, 1.0f},
                            new Color[]{
                                    Theme.HIGHLIGHT_CHECK,
                                    new Color(239, 68, 68, 130),
                                    new Color(239, 68, 68, 0)
                            },
                            MultipleGradientPaint.CycleMethod.NO_CYCLE);
                    g2.setPaint(checkGlow);
                    g2.fillRect(x, y, m.squareSize, m.squareSize);

                    g2.setColor(Theme.ACCENT_RED);
                    g2.setStroke(new BasicStroke(2.5f));
                    g2.drawRect(x + 1, y + 1, m.squareSize - 3, m.squareSize - 3);
                }

                // Subtle hover feedback
                if (sq == hoveredSquare && (legalDestinations.containsKey(sq)
                        || (board.getPiece(sq) != null && board.getPiece(sq).getColor() == board.getSideToMove()))) {
                    g2.setColor(Theme.HIGHLIGHT_HOVER);
                    g2.fillRect(x, y, m.squareSize, m.squareSize);
                }

                // Coordinate labels along left and bottom edges
                g2.setFont(Theme.FONT_COORD);
                Color coordColor = isLight ? Theme.SQUARE_DARK : Theme.SQUARE_LIGHT;
                if (file == 0) {
                    g2.setColor(coordColor);
                    g2.drawString(String.valueOf(rank + 1), x + 4, y + 13);
                }
                if (rank == 0) {
                    g2.setColor(coordColor);
                    String fileLabel = String.valueOf((char) ('a' + file));
                    int textW = g2.getFontMetrics().stringWidth(fileLabel);
                    g2.drawString(fileLabel, x + m.squareSize - textW - 4, y + m.squareSize - 4);
                }

                // Chess piece
                Piece piece = board.getPiece(sq);
                if (piece != null) {
                    int pad = Math.max(3, m.squareSize / 14);
                    PieceRenderer.drawPiece(g2, piece, x + pad, y + pad, m.squareSize - pad * 2);
                }

                // Legal move overlay indicator
                Move legalMove = legalDestinations.get(sq);
                if (legalMove != null) {
                    drawLegalMoveIndicator(g2, x, y, m.squareSize, legalMove.isCapture());
                }
            }
        }

        g2.dispose();
    }

    private static void drawLegalMoveIndicator(Graphics2D g2, int x, int y, int squareSize, boolean isCapture) {
        if (isCapture) {
            int inset = Math.max(4, squareSize / 12);
            int diameter = squareSize - inset * 2;
            g2.setColor(Theme.HIGHLIGHT_LEGAL_RING);
            g2.setStroke(new BasicStroke(Math.max(3f, squareSize / 16f)));
            g2.draw(new Ellipse2D.Double(x + inset, y + inset, diameter, diameter));
        } else {
            double dotSize = squareSize * 0.28;
            double dx = x + (squareSize - dotSize) / 2.0;
            double dy = y + (squareSize - dotSize) / 2.0;
            g2.setColor(Theme.HIGHLIGHT_LEGAL_DOT);
            g2.fill(new Ellipse2D.Double(dx, dy, dotSize, dotSize));
            g2.setColor(new Color(255, 255, 255, 140));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new Ellipse2D.Double(dx, dy, dotSize, dotSize));
        }
    }

    private record BoardMetrics(int originX, int originY, int squareSize, int boardPx) {
    }
}
