package gui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

/**
 * Centralized dark-navy color palette, typography, and Swing component styling helpers.
 */
public final class Theme {
    public static final Color BG_NAVY = new Color(15, 23, 42);         // #0F172A
    public static final Color PANEL_SLATE = new Color(30, 41, 59);     // #1E293B
    public static final Color SURFACE_DARK = new Color(22, 32, 50);    // #162032
    public static final Color BORDER_MUTED = new Color(51, 65, 85);    // #334155

    public static final Color TEXT_PRIMARY = new Color(248, 250, 252); // #F8FAFC
    public static final Color TEXT_SECONDARY = new Color(148, 163, 184); // #94A3B8

    public static final Color ACCENT_GREEN = new Color(16, 185, 129);  // #10B981
    public static final Color ACCENT_GREEN_HOVER = new Color(5, 150, 105);
    public static final Color ACCENT_PURPLE = new Color(139, 92, 246); // #8B5CF6
    public static final Color ACCENT_PURPLE_HOVER = new Color(124, 58, 237);
    public static final Color ACCENT_BLUE = new Color(59, 130, 246);   // #3B82F6
    public static final Color ACCENT_BLUE_HOVER = new Color(37, 99, 235);
    public static final Color ACCENT_RED = new Color(239, 68, 68);     // #EF4444
    public static final Color ACCENT_RED_HOVER = new Color(220, 38, 38);
    public static final Color ACCENT_AMBER = new Color(245, 158, 11);  // #F59E0B

    // Board colors: cream & dark green
    public static final Color SQUARE_LIGHT = new Color(242, 229, 199); // Warm cream
    public static final Color SQUARE_DARK = new Color(62, 110, 78);    // Tournament dark green
    public static final Color BOARD_FRAME = new Color(20, 30, 48);

    // Board highlights
    public static final Color HIGHLIGHT_SELECTED = new Color(59, 130, 246, 135);
    public static final Color HIGHLIGHT_LAST_MOVE_LIGHT = new Color(218, 206, 98);
    public static final Color HIGHLIGHT_LAST_MOVE_DARK = new Color(118, 158, 72);
    public static final Color HIGHLIGHT_LEGAL_DOT = new Color(16, 185, 129, 205);
    public static final Color HIGHLIGHT_LEGAL_RING = new Color(139, 92, 246, 220);
    public static final Color HIGHLIGHT_HOVER = new Color(255, 255, 255, 45);
    public static final Color HIGHLIGHT_CHECK = new Color(239, 68, 68, 210);

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 20);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_MONO = new Font("Consolas", Font.PLAIN, 13);
    public static final Font FONT_COORD = new Font("Segoe UI", Font.BOLD, 11);

    private Theme() {
    }

    public static JPanel createCardPanel() {
        JPanel panel = new JPanel();
        panel.setBackground(PANEL_SLATE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_MUTED, 1),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        return panel;
    }

    public static JButton createAccentButton(String text, Color baseColor, Color hoverColor) {
        JButton button = new JButton(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill;
                if (!isEnabled()) {
                    fill = new Color(51, 65, 85);
                } else if (getModel().isPressed()) {
                    fill = hoverColor.darker();
                } else if (getModel().isRollover()) {
                    fill = hoverColor;
                } else {
                    fill = baseColor;
                }
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        button.setFont(FONT_SUBTITLE);
        button.setForeground(TEXT_PRIMARY);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setOpaque(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setPreferredSize(new Dimension(110, 36));
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.repaint();
            }
        });
        return button;
    }
}
