package gui;

import chess.Piece;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Vector Graphics2D renderer for Staunton chess pieces at arbitrary sizes.
 * Guarantees sharp rendering across all platforms and DPIs without font glyph issues.
 */
public final class PieceRenderer {
    private static final Color WHITE_TOP = new Color(255, 252, 240);
    private static final Color WHITE_BOTTOM = new Color(224, 212, 184);
    private static final Color WHITE_STROKE = new Color(45, 40, 35);
    private static final Color WHITE_DETAIL = new Color(95, 85, 72);

    private static final Color BLACK_TOP = new Color(68, 76, 94);
    private static final Color BLACK_BOTTOM = new Color(24, 28, 38);
    private static final Color BLACK_STROKE = new Color(10, 12, 18);
    private static final Color BLACK_DETAIL = new Color(180, 192, 214);

    private PieceRenderer() {
    }

    public static void drawPiece(Graphics2D g, Piece piece, int x, int y, int size) {
        if (piece == null || size <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        // Normalize into a 100x100 virtual coordinate space
        double scale = size / 100.0;
        AffineTransform transform = new AffineTransform();
        transform.translate(x, y);
        transform.scale(scale, scale);
        g2.transform(transform);

        boolean white = piece.isWhite();
        GradientPaint fill = white
                ? new GradientPaint(20, 12, WHITE_TOP, 80, 88, WHITE_BOTTOM)
                : new GradientPaint(20, 12, BLACK_TOP, 80, 88, BLACK_BOTTOM);
        Color strokeColor = white ? WHITE_STROKE : BLACK_STROKE;
        Color detailColor = white ? WHITE_DETAIL : BLACK_DETAIL;
        float strokeWidth = size >= 40 ? 2.6f : 3.5f;

        // Subtle soft ground shadow
        g2.setColor(new Color(0, 0, 0, 55));
        g2.fill(new Ellipse2D.Double(20, 84, 60, 10));

        switch (piece.getType()) {
            case PAWN -> drawPawn(g2, fill, strokeColor, detailColor, strokeWidth);
            case ROOK -> drawRook(g2, fill, strokeColor, detailColor, strokeWidth);
            case KNIGHT -> drawKnight(g2, fill, strokeColor, detailColor, strokeWidth);
            case BISHOP -> drawBishop(g2, fill, strokeColor, detailColor, strokeWidth);
            case QUEEN -> drawQueen(g2, fill, strokeColor, detailColor, strokeWidth);
            case KING -> drawKing(g2, fill, strokeColor, detailColor, strokeWidth);
        }

        g2.dispose();
    }

    private static void fillAndStroke(Graphics2D g2, Shape shape, GradientPaint fill, Color stroke, float width) {
        g2.setPaint(fill);
        g2.fill(shape);
        g2.setColor(stroke);
        g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(shape);
    }

    private static void drawBase(Graphics2D g2, GradientPaint fill, Color stroke, float width, double left, double right) {
        RoundRectangle2D lower = new RoundRectangle2D.Double(left, 79, right - left, 9, 6, 6);
        RoundRectangle2D upper = new RoundRectangle2D.Double(left + 4, 73, (right - left) - 8, 7, 4, 4);
        fillAndStroke(g2, upper, fill, stroke, width);
        fillAndStroke(g2, lower, fill, stroke, width);
    }

    private static void drawPawn(Graphics2D g2, GradientPaint fill, Color stroke, Color detail, float w) {
        Path2D body = new Path2D.Double();
        body.moveTo(41, 40);
        body.curveTo(38, 56, 33, 66, 29, 74);
        body.lineTo(71, 74);
        body.curveTo(67, 66, 62, 56, 59, 40);
        body.closePath();
        fillAndStroke(g2, body, fill, stroke, w);

        RoundRectangle2D collar = new RoundRectangle2D.Double(36, 37, 28, 6, 4, 4);
        fillAndStroke(g2, collar, fill, stroke, w);

        Ellipse2D head = new Ellipse2D.Double(37, 16, 26, 24);
        fillAndStroke(g2, head, fill, stroke, w);

        drawBase(g2, fill, stroke, w, 23, 77);
        g2.setColor(detail);
        g2.setStroke(new BasicStroke(1.6f));
        g2.drawLine(32, 74, 68, 74);
    }

    private static void drawRook(Graphics2D g2, GradientPaint fill, Color stroke, Color detail, float w) {
        Path2D tower = new Path2D.Double();
        tower.moveTo(27, 16);
        tower.lineTo(35, 16);
        tower.lineTo(35, 23);
        tower.lineTo(44, 23);
        tower.lineTo(44, 16);
        tower.lineTo(56, 16);
        tower.lineTo(56, 23);
        tower.lineTo(65, 23);
        tower.lineTo(65, 16);
        tower.lineTo(73, 16);
        tower.lineTo(73, 31);
        tower.lineTo(66, 36);
        tower.lineTo(68, 74);
        tower.lineTo(32, 74);
        tower.lineTo(34, 36);
        tower.lineTo(27, 31);
        tower.closePath();
        fillAndStroke(g2, tower, fill, stroke, w);

        g2.setColor(detail);
        g2.setStroke(new BasicStroke(1.8f));
        g2.drawLine(34, 36, 66, 36);
        g2.drawLine(33, 66, 67, 66);

        drawBase(g2, fill, stroke, w, 21, 79);
    }

    private static void drawKnight(Graphics2D g2, GradientPaint fill, Color stroke, Color detail, float w) {
        Path2D horse = new Path2D.Double();
        horse.moveTo(30, 74);
        horse.lineTo(72, 74);
        horse.curveTo(73, 52, 68, 30, 56, 19);
        horse.lineTo(55, 11);
        horse.lineTo(46, 18);
        horse.lineTo(41, 13);
        horse.lineTo(38, 22);
        horse.curveTo(30, 29, 23, 39, 21, 47);
        horse.curveTo(20, 51, 25, 54, 30, 52);
        horse.lineTo(40, 47);
        horse.curveTo(45, 45, 47, 49, 43, 55);
        horse.curveTo(37, 62, 31, 66, 30, 74);
        horse.closePath();
        fillAndStroke(g2, horse, fill, stroke, w);

        // Eye & mane accents
        g2.setColor(detail);
        g2.fill(new Ellipse2D.Double(34, 30, 4.2, 4.2));
        g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Path2D.Double() {{
            moveTo(57, 25);
            curveTo(64, 36, 66, 52, 65, 67);
        }});

        drawBase(g2, fill, stroke, w, 22, 78);
    }

    private static void drawBishop(Graphics2D g2, GradientPaint fill, Color stroke, Color detail, float w) {
        Path2D body = new Path2D.Double();
        body.moveTo(50, 19);
        body.curveTo(35, 31, 33, 47, 40, 56);
        body.curveTo(36, 63, 32, 68, 29, 74);
        body.lineTo(71, 74);
        body.curveTo(68, 68, 64, 63, 60, 56);
        body.curveTo(67, 47, 65, 31, 50, 19);
        body.closePath();
        fillAndStroke(g2, body, fill, stroke, w);

        Ellipse2D finial = new Ellipse2D.Double(45.5, 11, 9, 9);
        fillAndStroke(g2, finial, fill, stroke, w);

        RoundRectangle2D collar = new RoundRectangle2D.Double(37, 53, 26, 6, 4, 4);
        fillAndStroke(g2, collar, fill, stroke, w);

        // Miter cross-cut
        g2.setColor(detail);
        g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(45, 33, 55, 43);
        g2.drawLine(53, 33, 46, 41);

        drawBase(g2, fill, stroke, w, 21, 79);
    }

    private static void drawQueen(Graphics2D g2, GradientPaint fill, Color stroke, Color detail, float w) {
        Path2D crown = new Path2D.Double();
        crown.moveTo(27, 74);
        crown.lineTo(73, 74);
        crown.lineTo(70, 58);
        crown.lineTo(80, 29);
        crown.lineTo(63, 45);
        crown.lineTo(62, 22);
        crown.lineTo(52, 43);
        crown.lineTo(50, 18);
        crown.lineTo(48, 43);
        crown.lineTo(38, 22);
        crown.lineTo(37, 45);
        crown.lineTo(20, 29);
        crown.lineTo(30, 58);
        crown.closePath();
        fillAndStroke(g2, crown, fill, stroke, w);

        // Crown tip orbs
        double[][] orbs = {{17, 23}, {35, 17}, {47, 13}, {59, 17}, {77, 23}};
        for (double[] orb : orbs) {
            fillAndStroke(g2, new Ellipse2D.Double(orb[0], orb[1], 6, 6), fill, stroke, w * 0.8f);
        }

        g2.setColor(detail);
        g2.setStroke(new BasicStroke(1.9f));
        g2.drawLine(31, 61, 69, 61);
        g2.drawLine(29, 68, 71, 68);

        drawBase(g2, fill, stroke, w, 20, 80);
    }

    private static void drawKing(Graphics2D g2, GradientPaint fill, Color stroke, Color detail, float w) {
        // Top cross
        Rectangle2D vBar = new Rectangle2D.Double(47.5, 9, 5, 16);
        Rectangle2D hBar = new Rectangle2D.Double(42.5, 13, 15, 5);
        fillAndStroke(g2, vBar, fill, stroke, w * 0.85f);
        fillAndStroke(g2, hBar, fill, stroke, w * 0.85f);

        Path2D body = new Path2D.Double();
        body.moveTo(28, 74);
        body.lineTo(72, 74);
        body.lineTo(69, 58);
        body.curveTo(81, 46, 80, 30, 67, 27);
        body.curveTo(58, 25, 53, 31, 50, 36);
        body.curveTo(47, 31, 42, 25, 33, 27);
        body.curveTo(20, 30, 19, 46, 31, 58);
        body.closePath();
        fillAndStroke(g2, body, fill, stroke, w);

        g2.setColor(detail);
        g2.setStroke(new BasicStroke(2.0f));
        g2.drawLine(50, 36, 50, 57);
        g2.drawLine(32, 60, 68, 60);
        g2.drawLine(30, 67, 70, 67);

        drawBase(g2, fill, stroke, w, 20, 80);
    }
}
