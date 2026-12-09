package gui;

import chess.Piece;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * Modal dark-themed pawn promotion selector supporting Queen, Rook, Bishop, and Knight.
 */
public final class PromotionDialog extends JDialog {
    private Piece selectedPiece;

    private PromotionDialog(Frame owner, Piece.Color color) {
        super(owner, "Pawn Promotion", true);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(10, 12));
        root.setBackground(Theme.BG_NAVY);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.ACCENT_PURPLE, 2),
                BorderFactory.createEmptyBorder(14, 16, 16, 16)));

        JLabel title = new JLabel("Choose Promotion Piece", SwingConstants.CENTER);
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        root.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(1, 4, 10, 0));
        grid.setOpaque(false);

        Piece.Type[] choices = {
                Piece.Type.QUEEN,
                Piece.Type.ROOK,
                Piece.Type.BISHOP,
                Piece.Type.KNIGHT
        };
        String[] labels = {"Queen", "Rook", "Bishop", "Knight"};

        for (int i = 0; i < choices.length; i++) {
            Piece promoPiece = Piece.of(color, choices[i]);
            grid.add(createChoiceButton(promoPiece, labels[i]));
        }

        root.add(grid, BorderLayout.CENTER);
        setContentPane(root);
        pack();
        setLocationRelativeTo(owner);
    }

    private JButton createChoiceButton(Piece piece, String label) {
        JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = getModel().isRollover() ? Theme.ACCENT_PURPLE : Theme.PANEL_SLATE;
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(getModel().isRollover() ? Theme.TEXT_PRIMARY : Theme.BORDER_MUTED);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);

                int iconSize = 62;
                int ix = (getWidth() - iconSize) / 2;
                PieceRenderer.drawPiece(g2, piece, ix, 6, iconSize);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setText(label);
        btn.setVerticalTextPosition(SwingConstants.BOTTOM);
        btn.setHorizontalTextPosition(SwingConstants.CENTER);
        btn.setForeground(Theme.TEXT_PRIMARY);
        btn.setFont(Theme.FONT_SUBTITLE);
        btn.setBorder(BorderFactory.createEmptyBorder(66, 6, 8, 6));
        btn.setPreferredSize(new Dimension(88, 100));
        btn.setContentAreaFilled(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                btn.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                btn.repaint();
            }
        });
        btn.addActionListener(e -> {
            selectedPiece = piece;
            dispose();
        });
        return btn;
    }

    public static Piece showDialog(Frame owner, Piece.Color color) {
        PromotionDialog dialog = new PromotionDialog(owner, color);
        dialog.setVisible(true);
        return dialog.selectedPiece;
    }
}
