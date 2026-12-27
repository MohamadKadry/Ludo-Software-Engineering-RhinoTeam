package View;

import Model.Difficulty;
import Model.PlayerColor;
import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** Picture of a Felt Table board, shared by the home and setup screens. Draws no game state. */
final class TableArt {
    // Fixed colours: the table illustration is a wooden object and looks the same in the light and dark modes.
    private static final Color BRASS = new Color(0xB08D3C), BRASS_LIGHT = new Color(0xE2C27A), CREAM = new Color(0xF6F0DC), WOOD_DARK = BoardPanel.WOOD_DARK;
    private TableArt() { }

    /** The board tilted as if seen from a chair at the table, with its shadow, centred in a w×h area. */
    static void paintTilted(Graphics2D g, float w, float h, Difficulty level, float alpha, ToIntFunction<PlayerColor> seatOf) {
        paintTilted(g, w, h, Model.GameSettings.of(level), alpha, seatOf);
    }
    /** The same, for a game's rules: a custom game shows its own number of question and surprise squares. */
    static void paintTilted(Graphics2D g, float w, float h, Model.GameSettings rules, float alpha, ToIntFunction<PlayerColor> seatOf) {
        float side = Math.min(w * 0.74f, h * 1.05f);
        float sy = h * 0.47f + side * 0.36f;
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2, sy), side * 0.62f, new float[]{0f, 1f},
            new Color[]{new Color(0, 0, 0, 110), new Color(0, 0, 0, 0)}));
        g.fill(new Ellipse2D.Float(w / 2 - side * 0.62f, sy - side * 0.12f, side * 1.24f, side * 0.24f));
        AffineTransform before = g.getTransform();
        g.translate(w / 2, h * 0.47f);
        g.scale(1, 0.62);
        g.rotate(Math.toRadians(-8));
        paint(g, rules, side, alpha, seatOf);
        g.setTransform(before);
    }

/**
 * Draws a board centred on the origin, {@code side} wide: wooden frame, brass line, felt, castles,
 * track and centre. {@code seatOf} gives the seat holding a colour, or -1; empty castles are dimmed
 * and seat 1 gets a small brass star.
 */
static void paint(Graphics2D g, Difficulty level, float side, float alpha, ToIntFunction<PlayerColor> seatOf) {
    paint(g, Model.GameSettings.of(level), side, alpha, seatOf);
}
static void paint(Graphics2D g, Model.GameSettings rules, float side, float alpha, ToIntFunction<PlayerColor> seatOf) {
        Difficulty level = rules.board();
        Composite before = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0, Math.min(1, alpha))));
        float half = side / 2, frame = side * 0.045f;
        // wooden frame with brass line, then felt
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Float(-half + 6, -half + 14, side, side, 26, 26));
        g.setPaint(new GradientPaint(-half, -half, new Color(0x6A4527), half, half, WOOD_DARK));
        g.fill(new RoundRectangle2D.Float(-half, -half, side, side, 26, 26));
        g.setColor(BRASS); g.setStroke(new BasicStroke(2.5f));
        g.draw(new RoundRectangle2D.Float(-half + frame * 0.45f, -half + frame * 0.45f, side - frame * 0.9f, side - frame * 0.9f, 20, 20));
        float in = side - 2 * frame, x0 = -half + frame, y0 = -half + frame;
        g.setPaint(new RadialGradientPaint(new Point2D.Float(x0 + in * 0.4f, y0 + in * 0.3f), in * 0.8f, new float[]{0f, 1f},
            new Color[]{BoardPanel.FELT_LIGHT, BoardPanel.FELT_DARK}));
        g.fill(new RoundRectangle2D.Float(x0, y0, in, in, 14, 14));

        int n = level == Difficulty.EASY ? 15 : level == Difficulty.MEDIUM ? 17 : 19, d = (n - 15) / 2;
        float pad = in * 0.025f, u = (in - 2 * pad) / n, bx = x0 + pad, by = y0 + pad;
        // castles: Easy has green top-left; larger boards turn one step (red top-left)
        PlayerColor[] corner = level == Difficulty.EASY
            ? new PlayerColor[]{PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED}
            : new PlayerColor[]{PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE};
        int[][] origin = {{0, 0}, {9, 0}, {9, 9}, {0, 9}};
        for (int k = 0; k < 4; k++) {
            PlayerColor col = corner[k]; boolean seated = seatOf.applyAsInt(col) >= 0;
            float cx = bx + (origin[k][0] + d) * u, cy = by + (origin[k][1] + d) * u;
            Color c = Theme.piece(col);
            g.setColor(seated ? c : new Color(c.getRed(), c.getGreen(), c.getBlue(), 70));
            g.fill(new RoundRectangle2D.Float(cx + u * 0.12f, cy + u * 0.12f, 6 * u - u * 0.24f, 6 * u - u * 0.24f, u * 1.2f, u * 1.2f));
            g.setColor(new Color(CREAM.getRed(), CREAM.getGreen(), CREAM.getBlue(), seated ? 255 : 90));
            g.fill(new RoundRectangle2D.Float(cx + u * 0.9f, cy + u * 1.2f, u * 4.2f, u * 4.2f, u * 0.9f, u * 0.9f));
            if (seated) {
                int seat = seatOf.applyAsInt(col);
                for (int p = 0; p < 4; p++)
                    SoldierPiece.paint(g, col, cx + u * (2.1 + (p % 2) * 2.0), cy + u * (2.5 + (p / 2) * 2.0), u * 0.42, 0);
                g.setColor(BRASS_LIGHT); g.setStroke(new BasicStroke(Math.max(1f, u * 0.08f)));
                g.draw(new RoundRectangle2D.Float(cx + u * 0.12f, cy + u * 0.12f, 6 * u - u * 0.24f, 6 * u - u * 0.24f, u * 1.2f, u * 1.2f));
                if (seat == 0) {   // seat 1 moves first: a small brass star on its castle
                    g.fill(star(cx + u * 5.2f, cy + u * 0.75f, u * 0.42f, u * 0.18f));
                }
            }
        }
        // track: rings and the classic cross
        for (int[] cell : cells(n, d, level, marks(rules))) {
            Color fill = switch (cell[2]) {
                case 1 -> BRASS; case 2 -> Theme.piece(PlayerColor.GREEN); case 3 -> Theme.piece(PlayerColor.YELLOW);
                case 4 -> Theme.piece(PlayerColor.RED); case 5 -> new Color(0x2B2238); default -> CREAM;
            };
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Float(bx + cell[0] * u + u * 0.08f, by + cell[1] * u + u * 0.08f, u * 0.84f, u * 0.84f, u * 0.3f, u * 0.3f));
        }
        // home lanes and the brass centre
        float mid = (n - 1) / 2f;
        PlayerColor[] laneColor = level == Difficulty.EASY
            ? new PlayerColor[]{PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED}
            : new PlayerColor[]{PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE};
        int[][] dir = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
        for (int k = 0; k < 4; k++) {
            g.setColor(Theme.tint(laneColor[k]));
            for (int i = 1; i <= 6; i++) {
                float cx = mid + dir[k][0] * (7 - i), cy = mid + dir[k][1] * (7 - i);
                g.fill(new RoundRectangle2D.Float(bx + cx * u + u * 0.08f, by + cy * u + u * 0.08f, u * 0.84f, u * 0.84f, u * 0.3f, u * 0.3f));
            }
        }
        float cx = bx + (mid + 0.5f) * u, cy = by + (mid + 0.5f) * u, r = u * 1.3f;
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), r, new float[]{0f, 1f}, new Color[]{BRASS_LIGHT, new Color(0x8C6A22)}));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
        g.setColor(new Color(0xFFF1C9)); g.fill(star(cx, cy, r * 0.55f, r * 0.24f));
        g.setComposite(before);
    }

    /** Track cells of a preview board: {column, row, kind}; kind 0 path, 1 safe, 2-4 question (easy/medium/hard), 5 surprise. */
    static List<int[]> cells(int n, int d, Difficulty level) { return cells(n, d, level, marks(Model.GameSettings.of(level))); }

    /**
     * Special squares for the picture, {route index, kind}. A level keeps its fixed, even spread; custom rules
     * spread their own safe, question and surprise squares evenly round the route (the game places them at random).
     */
    static int[][] marks(Model.GameSettings rules) {
        if (!rules.custom()) return marks(rules.board());
        int[] counts = {4 * (rules.board().ordinal() + 1), rules.easyQuestions(), rules.mediumQuestions(), rules.hardQuestions(), rules.surprises()};
        List<Integer> kinds = new ArrayList<>();
        for (boolean added = true; added; ) {   // round robin, so the kinds mix along the route
            added = false;
            for (int k = 0; k < counts.length; k++) if (counts[k] > 0) { counts[k]--; kinds.add(k + 1); added = true; }
        }
        int size = rules.squares(), total = kinds.size();
        int[][] marks = new int[total][];
        for (int i = 0; i < total; i++) marks[i] = new int[]{(int) ((i + 0.5) * size / total), kinds.get(i)};
        return marks;
    }

    private static int[][] marks(Difficulty level) {
        return switch (level) {   // a fixed, even spread for the picture (the game places them at random)
            case EASY -> new int[][]{{9, 1}, {22, 1}, {35, 1}, {48, 1}};
            case MEDIUM -> new int[][]{{5,1},{20,1},{37,1},{52,1},{75,1},{90,1},{101,1},{110,1},{12,2},{70,2},{30,3},{96,3},{46,4},{108,4},{58,5},{84,5}};
            case HARD -> new int[][]{{6,1},{21,1},{38,1},{55,1},{70,1},{90,1},{110,1},{128,1},{141,1},{160,1},{170,1},{182,1},
                {13,2},{77,2},{150,2},{31,3},{100,3},{165,3},{48,4},{120,4},{176,4},{62,5},{95,5},{135,5}};
        };
    }

    static List<int[]> cells(int n, int d, Difficulty level, int[][] marks) {
        int[][] easy = {{0,6},{1,6},{2,6},{3,6},{4,6},{5,6},{6,5},{6,4},{6,3},{6,2},{6,1},{6,0},{7,0},{8,0},{8,1},{8,2},{8,3},{8,4},{8,5},{9,6},{10,6},{11,6},{12,6},{13,6},{14,6},{14,7},{14,8},{13,8},{12,8},{11,8},{10,8},{9,8},{8,9},{8,10},{8,11},{8,12},{8,13},{8,14},{7,14},{6,14},{6,13},{6,12},{6,11},{6,10},{6,9},{5,8},{4,8},{3,8},{2,8},{1,8},{0,8},{0,7}};
        List<int[]> route = new ArrayList<>();
        for (int layer = 0; layer < d; layer++) {
            int lo = layer, hi = n - 1 - layer;
            for (int x = lo; x <= hi; x++) route.add(new int[]{x, lo, 0});
            for (int y = lo + 1; y <= hi; y++) route.add(new int[]{hi, y, 0});
            for (int x = hi - 1; x >= lo; x--) route.add(new int[]{x, hi, 0});
            for (int y = hi - 1; y > lo; y--) route.add(new int[]{lo, y, 0});
        }
        for (int[] p : easy) route.add(new int[]{p[0] + d, p[1] + d, 0});
        for (int[] m : marks) if (m[0] < route.size()) route.get(m[0])[2] = m[1];
        return route;
    }

    static Shape star(float cx, float cy, float outer, float inner) {
        Path2D p = new Path2D.Float();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5; float r = i % 2 == 0 ? outer : inner;
            float px = (float) (cx + r * Math.cos(a)), py = (float) (cy + r * Math.sin(a));
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.closePath(); return p;
    }
}
