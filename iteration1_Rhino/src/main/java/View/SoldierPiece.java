package View;

import Model.PlayerColor;
import java.awt.*;
import java.awt.geom.*;

/**
 * Paints the "commander" soldier game piece: a glossy figure in the team colour with a gold crown,
 * a team-colour jewel, a cape and a round base. Pure drawing: no game state is read or changed.
 *
 * <p>The jewel keeps the old per-colour shapes (circle for green, square for yellow, diamond for blue,
 * triangle for red), so pieces can still be told apart without relying on colour alone.
 */
final class SoldierPiece {
    private SoldierPiece() { }

    static final Color GOLD_LIGHT = new Color(0xFFE27A), GOLD = new Color(0xE8B523), GOLD_DARK = new Color(0x9C6F0C);
    static final Color EYE = new Color(0x1A1D26);

    /** Height of the figure for a given piece radius, so callers can place it. */
    static double height(double radius) { return radius * 2.5; }

    /**
     * Draws the soldier centred on (cx, cy). {@code radius} is the board's piece radius; the figure is
     * about 2.5 radii tall and 1.7 radii wide. {@code number} (1-4) is printed on the robe; 0 = none.
     */
    static void paint(Graphics2D original, PlayerColor color, double cx, double cy, double radius, int number) {
        Graphics2D g = (Graphics2D) original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            Color mid = Theme.piece(color), light = mix(mid, Color.WHITE, 0.38), dark = mix(mid, Color.BLACK, 0.42);
            double h = height(radius), top = cy - h * 0.5, s = h / 100.0;   // s: one unit of a 100-unit-tall figure
            double baseY = top + 86 * s;

            // Ground shadow
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new Ellipse2D.Double(cx - 34 * s, baseY + 4 * s, 68 * s, 14 * s));

            // Base: rim, then top disc
            g.setPaint(new GradientPaint((float) cx, (float) (baseY - 4 * s), mid, (float) cx, (float) (baseY + 12 * s), dark));
            g.fill(new RoundRectangle2D.Double(cx - 32 * s, baseY - 4 * s, 64 * s, 16 * s, 26 * s, 16 * s));
            g.setPaint(new GradientPaint((float) (cx - 30 * s), (float) baseY, light, (float) (cx + 30 * s), (float) baseY, mid));
            g.fill(new Ellipse2D.Double(cx - 32 * s, baseY - 11 * s, 64 * s, 16 * s));

            // Cape: a bell from the shoulders to the base, darker at the sides
            Path2D cape = new Path2D.Double();
            cape.moveTo(cx - 9 * s, top + 40 * s);
            cape.curveTo(cx - 20 * s, top + 52 * s, cx - 28 * s, top + 68 * s, cx - 29 * s, baseY - 2 * s);
            cape.curveTo(cx - 10 * s, baseY + 3 * s, cx + 10 * s, baseY + 3 * s, cx + 29 * s, baseY - 2 * s);
            cape.curveTo(cx + 28 * s, top + 68 * s, cx + 20 * s, top + 52 * s, cx + 9 * s, top + 40 * s);
            cape.closePath();
            g.setPaint(new LinearGradientPaint((float) (cx - 29 * s), 0f, (float) (cx + 29 * s), 0f,
                new float[]{0f, 0.5f, 1f}, new Color[]{dark, mid, dark}));
            g.fill(cape);

            // Robe: the lighter front panel
            Path2D robe = new Path2D.Double();
            robe.moveTo(cx - 7 * s, top + 41 * s);
            robe.curveTo(cx - 11 * s, top + 58 * s, cx - 15 * s, top + 72 * s, cx - 16 * s, baseY - 1 * s);
            robe.curveTo(cx - 5 * s, baseY + 1 * s, cx + 5 * s, baseY + 1 * s, cx + 16 * s, baseY - 1 * s);
            robe.curveTo(cx + 15 * s, top + 72 * s, cx + 11 * s, top + 58 * s, cx + 7 * s, top + 41 * s);
            robe.closePath();
            g.setPaint(new LinearGradientPaint((float) (cx - 16 * s), 0f, (float) (cx + 16 * s), 0f,
                new float[]{0f, 0.35f, 1f}, new Color[]{mid, light, mid}));
            g.fill(robe);

            // Collar
            g.setColor(mid);
            g.fill(new Ellipse2D.Double(cx - 12 * s, top + 37 * s, 24 * s, 8 * s));
            g.setColor(new Color(255, 255, 255, 70));
            g.fill(new Ellipse2D.Double(cx - 10 * s, top + 37.5 * s, 20 * s, 4 * s));

            // Gloss streak down the robe
            g.setColor(new Color(255, 255, 255, 95));
            g.fill(new RoundRectangle2D.Double(cx - 8 * s, top + 47 * s, 3.5 * s, 28 * s, 3.5 * s, 3.5 * s));

            // Head: a glossy sphere
            double hr = 16 * s, hx = cx, hy = top + 28 * s;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(hx - hr * 0.35, hy - hr * 0.4), (float) (hr * 1.5),
                new float[]{0f, 0.55f, 1f}, new Color[]{light, mid, dark}));
            g.fill(new Ellipse2D.Double(hx - hr, hy - hr, 2 * hr, 2 * hr));
            g.setColor(new Color(255, 255, 255, 150));
            g.fill(new Ellipse2D.Double(hx - hr * 0.62, hy - hr * 0.72, hr * 0.55, hr * 0.38));

            // Eyes
            g.setColor(EYE);
            for (int side = -1; side <= 1; side += 2)
                g.fill(new Ellipse2D.Double(hx + side * 5.4 * s - 2.1 * s, hy + 1 * s - 2.9 * s, 4.2 * s, 5.8 * s));

            // Crown: three points on a band, in gold
            double cw = 27 * s, cyTop = top - 2 * s, cyBand = top + 14 * s, dip = top + 7 * s;
            Path2D crown = new Path2D.Double();
            crown.moveTo(cx - cw / 2, cyBand);
            crown.lineTo(cx - cw / 2 - 1.5 * s, cyTop + 3 * s);   // left point
            crown.lineTo(cx - cw / 4, dip);
            crown.lineTo(cx, cyTop);                            // centre point
            crown.lineTo(cx + cw / 4, dip);
            crown.lineTo(cx + cw / 2 + 1.5 * s, cyTop + 3 * s);   // right point
            crown.lineTo(cx + cw / 2, cyBand);
            crown.closePath();
            g.setPaint(new GradientPaint((float) cx, (float) cyTop, GOLD_LIGHT, (float) cx, (float) cyBand, GOLD));
            g.fill(crown);
            g.setColor(GOLD_DARK); g.setStroke(new BasicStroke((float) Math.max(0.7, 1.1 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(crown);
            g.setColor(new Color(GOLD_DARK.getRed(), GOLD_DARK.getGreen(), GOLD_DARK.getBlue(), 120));
            g.fill(new Rectangle2D.Double(cx - cw / 2, cyBand - 3 * s, cw, 3 * s));
            g.setColor(GOLD_LIGHT);   // small balls on the three points
            for (double[] tip : new double[][]{{cx - cw / 2 - 1.5 * s, cyTop + 3 * s}, {cx, cyTop}, {cx + cw / 2 + 1.5 * s, cyTop + 3 * s}})
                g.fill(new Ellipse2D.Double(tip[0] - 1.8 * s, tip[1] - 1.8 * s, 3.6 * s, 3.6 * s));

            // Jewel in the team colour; its shape also differs per colour
            Shape jewel = jewel(color, cx, cyBand - 6.5 * s, 3.1 * s);
            g.setColor(Color.WHITE); g.fill(jewel(color, cx, cyBand - 6.5 * s, 4.2 * s));
            g.setColor(dark.darker()); g.fill(jewel);
            g.setColor(mid); g.fill(jewel(color, cx, cyBand - 6.5 * s, 2.3 * s));

            // Piece number on the robe
            if (number > 0) {
                String text = Integer.toString(number);
                float size = (float) Math.max(8, 15 * s);
                g.setFont(Fonts.ui(Fonts.Weight.BOLD, size));
                FontMetrics fm = g.getFontMetrics();
                float tx = (float) (cx - fm.stringWidth(text) / 2.0), ty = (float) (top + 70 * s);
                g.setColor(new Color(0, 0, 0, 90)); g.drawString(text, tx + 0.6f, ty + 0.8f);
                g.setColor(Theme.onPiece(color)); g.drawString(text, tx, ty);
            }
        } finally { g.dispose(); }
    }

    /** Jewel shape: circle (green), square (yellow), diamond (blue), triangle (red), like the old pieces. */
    static Shape jewel(PlayerColor color, double cx, double cy, double r) {
        return switch (color) {
            case GREEN -> new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
            case YELLOW -> new Rectangle2D.Double(cx - r * 0.88, cy - r * 0.88, r * 1.76, r * 1.76);
            case BLUE -> { Path2D p = new Path2D.Double(); p.moveTo(cx, cy - r * 1.15); p.lineTo(cx + r * 1.15, cy); p.lineTo(cx, cy + r * 1.15); p.lineTo(cx - r * 1.15, cy); p.closePath(); yield p; }
            case RED -> { Path2D p = new Path2D.Double(); p.moveTo(cx, cy - r * 1.1); p.lineTo(cx + r * 1.1, cy + r * 0.85); p.lineTo(cx - r * 1.1, cy + r * 0.85); p.closePath(); yield p; }
        };
    }

    static Color mix(Color a, Color b, double t) {
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
            (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
            (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
