package View;

import Model.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Paints the model topology and pieces; no movement or turn decisions are made here.
 * Pieces have a different shape per colour (circle, rounded square, diamond, triangle) so players
 * can be told apart without colour. Movable pieces get a pulsing ring.
 */
public final class BoardPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private GameSnapshot snapshot;
    private final BiConsumer<Integer, Integer> selection;
    private transient List<Hit> hits = new ArrayList<>();
    private record Hit(Shape shape, int player, int piece, String text, boolean movable) { }
    private final javax.swing.Timer pulse;
    private float phase;

    public BoardPanel(BiConsumer<Integer, Integer> selection) {
        this.selection = selection; setName("board"); setOpaque(false);
        setPreferredSize(new Dimension(620, 620)); setMinimumSize(new Dimension(300, 300));
        getAccessibleContext().setAccessibleName("Ludo board; the numbered piece buttons in the side panel also select pieces");
        ToolTipManager.sharedInstance().registerComponent(this);
        pulse = new javax.swing.Timer(40, e -> { phase = (phase + 0.04f) % 1f; repaint(); });
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                for (int i = hits.size() - 1; i >= 0; i--) {
                    Hit hit = hits.get(i);
                    if (hit.shape.contains(e.getPoint())) { selection.accept(hit.player, hit.piece); return; }
                }
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                boolean over = false;
                for (Hit hit : hits) if (hit.movable && hit.shape.contains(e.getPoint())) { over = true; break; }
                setCursor(Cursor.getPredefinedCursor(over ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        });
        addHierarchyListener(e -> { if (!isShowing()) pulse.stop(); else updatePulse(); });
    }

    public void display(GameSnapshot snapshot) { this.snapshot = snapshot; updatePulse(); repaint(); }

    private void updatePulse() {
        boolean any = snapshot != null && (!snapshot.availablePieces().isEmpty() && snapshot.phase() == TurnPhase.AWAITING_SELECTION
            || snapshot.phase() == TurnPhase.AWAITING_SURPRISE_TARGET);
        if (any && isShowing()) { if (!pulse.isRunning()) pulse.start(); } else pulse.stop();
    }

    @Override public String getToolTipText(MouseEvent event) {
        for (Hit hit : hits) if (hit.shape.contains(event.getPoint())) return hit.text;
        return "Select a ringed piece after rolling. The numbered buttons also select pieces.";
    }

    @Override protected void paintComponent(Graphics original) {
        super.paintComponent(original);
        if (snapshot == null) return;
        Graphics2D g = (Graphics2D) original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            float size = Math.max(60, Math.min(getWidth(), getHeight()) - 12);
            float ox = (getWidth() - size) / 2f, oy = (getHeight() - size) / 2f;
            for (int i = 6; i >= 1; i--) {
                g.setColor(new Color(0, 0, 0, 16));
                g.fill(new RoundRectangle2D.Float(ox - i + 1, oy + 6 - i + i, size + 2 * i - 2, size + 2 * i - 2, 24, 24));
            }
            g.setColor(Theme.PAPER); g.fill(new RoundRectangle2D.Float(ox, oy, size, size, 18, 18));
            float pad = Math.max(4, size * 0.012f), u = (size - 2 * pad) / snapshot.board().gridSize(), bx = ox + pad, by = oy + pad;

            for (PlayerColor color : PlayerColor.values()) drawCastle(g, color, bx, by, u);
            drawCentre(g, bx, by, u);
            for (Square square : snapshot.board().route()) drawSquare(g, square, bx, by, u);
            for (PlayerColor color : PlayerColor.values())
                for (Square square : snapshot.board().homePath(color)) drawSquare(g, square, bx, by, u);

            hits = new ArrayList<>();
            Map<Cell, List<int[]>> occupied = new LinkedHashMap<>();
            for (GameSnapshot.PlayerView player : snapshot.players()) {
                for (GameSnapshot.PieceView piece : player.pieces()) {
                    if (piece.inCastle()) {
                        Point2D c = castleCenter(player.color(), piece.id(), bx, by, u);
                        drawPiece(g, player, piece, c.getX(), c.getY(), u * 0.36);
                    } else occupied.computeIfAbsent(snapshot.board().pieceSquare(player.color(), piece.progress()).cell(), k -> new ArrayList<>())
                        .add(new int[]{player.id(), piece.id()});
                }
            }
            for (var entry : occupied.entrySet()) {
                Cell cell = entry.getKey(); List<int[]> list = entry.getValue();
                int count = list.size(), cols = (int) Math.ceil(Math.sqrt(count)), rows = (int) Math.ceil(count / (double) cols);
                double radius = count == 1 ? u * 0.36 : Math.min(u / (2.0 * cols), u / (2.0 * rows)) * 0.86;
                for (int i = 0; i < count; i++) {
                    int[] ids = list.get(i); GameSnapshot.PlayerView p = snapshot.players().get(ids[0]);
                    double cx = bx + (cell.column() + (i % cols + .5) / cols) * u, cy = by + (cell.row() + (i / cols + .5) / rows) * u;
                    drawPiece(g, p, p.pieces().get(ids[1]), cx, cy, radius);
                }
            }
        } finally { g.dispose(); }
    }

    private int[] castleOrigin(PlayerColor color) {
        int offset = (snapshot.board().gridSize() - 15) / 2;
        boolean right = offset > 0 ? color == PlayerColor.GREEN || color == PlayerColor.YELLOW
                                   : color == PlayerColor.YELLOW || color == PlayerColor.BLUE;
        boolean bottom = offset > 0 ? color == PlayerColor.BLUE || color == PlayerColor.YELLOW
                                    : color == PlayerColor.RED || color == PlayerColor.BLUE;
        return new int[]{offset + (right ? 9 : 0), offset + (bottom ? 9 : 0)};
    }

    private void drawCastle(Graphics2D g, PlayerColor color, float bx, float by, float u) {
        int[] o = castleOrigin(color);
        float x = bx + o[0] * u, y = by + o[1] * u, side = 6 * u, inset = Math.max(2, u * 0.08f);
        boolean current = snapshot.players().get(snapshot.currentPlayer()).color() == color;
        if (current) {
            g.setColor(Theme.BOARD_INK); g.setStroke(new BasicStroke(Math.max(2f, u * 0.08f)));
            g.draw(new RoundRectangle2D.Float(x + inset - u * 0.06f, y + inset - u * 0.06f, side - 2 * inset + u * 0.12f, side - 2 * inset + u * 0.12f, u * 0.7f, u * 0.7f));
        }
        g.setColor(Theme.piece(color));
        g.fill(new RoundRectangle2D.Float(x + inset, y + inset, side - 2 * inset, side - 2 * inset, u * 0.6f, u * 0.6f));
        g.setColor(Theme.PAPER);
        g.fill(new RoundRectangle2D.Float(x + 0.75f * u, y + 1.15f * u, 4.5f * u, 4.3f * u, u * 0.45f, u * 0.45f));

        String name = snapshot.players().stream().filter(p -> p.color() == color).map(GameSnapshot.PlayerView::name).findFirst().orElse(null);
        String text = name == null ? "Free seat" : name;
        Font font = Fonts.forText(text, Fonts.Weight.SEMIBOLD, Math.max(10f, u * 0.40f));
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        float max = side - 1.5f * u;
        String shown = text;
        while (fm.stringWidth(shown) > max && shown.length() > 2) shown = shown.substring(0, shown.length() - 2) + "…";
        g.setColor(name == null ? new Color(255, 255, 255, 170) : Theme.onPiece(color));
        float tx = Bidi.startsRightToLeft(shown) ? x + side - 0.75f * u - fm.stringWidth(shown) : x + 0.75f * u;
        g.drawString(shown, tx, y + 0.86f * u);

        for (int k = 0; k < 4; k++) {
            Point2D c = castleCenter(color, k, bx, by, u);
            float r = u * 0.42f;
            g.setColor(Theme.tint(color));
            g.setStroke(new BasicStroke(Math.max(1.2f, u * 0.05f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{u * 0.12f, u * 0.12f}, 0f));
            g.draw(new Ellipse2D.Double(c.getX() - r, c.getY() - r, 2 * r, 2 * r));
        }
    }

    private Point2D castleCenter(PlayerColor color, int piece, float bx, float by, float u) {
        int[] o = castleOrigin(color);
        return new Point2D.Double(bx + (o[0] + 1.95 + (piece % 2) * 2.1) * u, by + (o[1] + 2.25 + (piece / 2) * 2.1) * u);
    }

    private void drawCentre(Graphics2D g, float bx, float by, float u) {
        // The model's home paths run into the centre block, so only the middle cell is the shared finish.
        int middle = snapshot.board().gridSize() / 2;
        float l = bx + middle * u, t = by + middle * u, r = l + u, b = t + u;
        float cx = l + u / 2, cy = t + u / 2;
        float[][] tri = {{l, t, l, b}, {l, t, r, t}, {r, t, r, b}, {l, b, r, b}};
        PlayerColor[] side = {PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE, PlayerColor.RED};
        for (int i = 0; i < 4; i++) {
            Path2D p = new Path2D.Float(); p.moveTo(tri[i][0], tri[i][1]); p.lineTo(tri[i][2], tri[i][3]); p.lineTo(cx, cy); p.closePath();
            g.setColor(Theme.piece(side[i])); g.fill(p);
        }
    }

    private void drawSquare(Graphics2D g, Square square, float bx, float by, float u) {
        float x = bx + square.cell().column() * u, y = by + square.cell().row() * u;
        PlayerColor color = square.color();
        Color fill = switch (square.type()) {
            case HOME -> Theme.tint(color);
            case START -> Theme.tint(color);
            case QUESTION -> switch (square.questionDifficulty()) {
                case EASY -> new Color(76, 175, 80);
                case MEDIUM -> new Color(255, 213, 79);
                case HARD -> new Color(239, 83, 80);
            };
            case SURPRISE -> new Color(206, 147, 216);
            default -> Theme.PAPER;
        };
        Rectangle2D cell = new Rectangle2D.Float(x, y, u, u);
        g.setColor(fill); g.fill(cell);
        g.setColor(Theme.BOARD_LINE); g.setStroke(new BasicStroke(1f)); g.draw(cell);
        float cx = x + u / 2, cy = y + u / 2;
        switch (square.type()) {
            case START -> {
                g.setColor(Theme.deep(color));
                g.setFont(Fonts.ui(Fonts.Weight.BOLD, Math.max(10f, u * 0.56f)));
                FontMetrics fm = g.getFontMetrics();
                g.drawString("#", cx - fm.stringWidth("#") / 2f, cy + (fm.getAscent() - fm.getDescent()) / 2f);
            }
            case PROTECTED -> { g.setColor(Theme.BOARD_INK); g.fill(star(cx, cy, u * 0.33f, u * 0.15f)); }
            case ARROW -> {
                int middle = snapshot.board().gridSize() / 2;
                int dx = middle - square.cell().column(), dy = middle - square.cell().row();
                double angle = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 0 : Math.PI)
                                                          : (dy > 0 ? Math.PI / 2 : -Math.PI / 2);
                g.setColor(Theme.piece(color));
                g.fill(arrow(cx, cy, u * 0.34f, angle));
            }
            case QUESTION, SURPRISE -> {
                String symbol = square.type() == SquareType.QUESTION ? "?" : "!";
                g.setFont(Fonts.ui(Fonts.Weight.BOLD, Math.max(10f, u * 0.56f)));
                g.setColor(Theme.BOARD_INK);
                FontMetrics fm = g.getFontMetrics();
                g.drawString(symbol, cx - fm.stringWidth(symbol) / 2f, cy + (fm.getAscent() - fm.getDescent()) / 2f);
            }
            default -> { }
        }
    }

    private static Shape star(float cx, float cy, float outer, float inner) {
        Path2D p = new Path2D.Float();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5; float r = i % 2 == 0 ? outer : inner;
            float px = (float) (cx + r * Math.cos(a)), py = (float) (cy + r * Math.sin(a));
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.closePath(); return p;
    }

    private static Shape arrow(float cx, float cy, float s, double angle) {
        Path2D p = new Path2D.Float();
        p.moveTo(-s, -s * 0.28f); p.lineTo(s * 0.1f, -s * 0.28f); p.lineTo(s * 0.1f, -s * 0.75f); p.lineTo(s, 0);
        p.lineTo(s * 0.1f, s * 0.75f); p.lineTo(s * 0.1f, s * 0.28f); p.lineTo(-s, s * 0.28f); p.closePath();
        AffineTransform t = AffineTransform.getTranslateInstance(cx, cy); t.rotate(angle);
        return t.createTransformedShape(p);
    }

    /** Piece body: circle (green), rounded square (yellow), diamond (blue), triangle (red). */
    private static Shape pieceShape(PlayerColor color, double cx, double cy, double r) {
        return switch (color) {
            case GREEN -> new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
            case YELLOW -> new RoundRectangle2D.Double(cx - r * 0.9, cy - r * 0.9, r * 1.8, r * 1.8, r * 0.7, r * 0.7);
            case BLUE -> { Path2D p = new Path2D.Double(); p.moveTo(cx, cy - r * 1.1); p.lineTo(cx + r * 1.1, cy); p.lineTo(cx, cy + r * 1.1); p.lineTo(cx - r * 1.1, cy); p.closePath(); yield p; }
            case RED -> { Path2D p = new Path2D.Double(); p.moveTo(cx, cy - r * 1.05); p.lineTo(cx + r * 1.05, cy + r * 0.8); p.lineTo(cx - r * 1.05, cy + r * 0.8); p.closePath(); yield p; }
        };
    }

    private void drawPiece(Graphics2D g, GameSnapshot.PlayerView player, GameSnapshot.PieceView piece, double cx, double cy, double radius) {
        boolean movable = player.id() == snapshot.currentPlayer() && snapshot.phase() == TurnPhase.AWAITING_SELECTION
            && snapshot.availablePieces().contains(piece.id())
            || snapshot.phase() == TurnPhase.AWAITING_SURPRISE_TARGET && snapshot.surpriseTargets().contains(new PieceRef(player.id(), piece.id()));
        PlayerColor color = player.color();
        if (movable) {
            double wave = (Math.sin(phase * Math.PI * 2) + 1) / 2;   // 0..1
            double ring = radius * (1.45 + 0.18 * wave);
            g.setColor(new Color(0x12, 0x18, 0x26, (int) (60 + 80 * (1 - wave))));
            g.fill(new Ellipse2D.Double(cx - ring - 2, cy - ring - 2, 2 * ring + 4, 2 * ring + 4));
            g.setColor(Theme.BOARD_INK); g.setStroke(new BasicStroke((float) Math.max(2.2, radius * 0.16)));
            g.draw(new Ellipse2D.Double(cx - ring, cy - ring, 2 * ring, 2 * ring));
            g.setColor(Color.WHITE); g.setStroke(new BasicStroke((float) Math.max(1.4, radius * 0.08)));
            g.draw(new Ellipse2D.Double(cx - ring + 2.5, cy - ring + 2.5, 2 * ring - 5, 2 * ring - 5));
        }
        g.setColor(new Color(0, 0, 0, 55));
        g.fill(pieceShape(color, cx + radius * 0.06, cy + radius * 0.14, radius));
        Shape body = pieceShape(color, cx, cy, radius);
        g.setColor(Theme.piece(color)); g.fill(body);
        g.setColor(Color.WHITE); g.setStroke(new BasicStroke((float) Math.max(1.5, radius * 0.16), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(body);
        String number = Integer.toString(piece.id() + 1);
        g.setFont(Fonts.ui(Fonts.Weight.BOLD, (float) Math.max(9, radius * (color == PlayerColor.RED ? 0.85 : 1.0))));
        FontMetrics fm = g.getFontMetrics();
        double ty = cy + (fm.getAscent() - fm.getDescent()) / 2.0 + (color == PlayerColor.RED ? radius * 0.2 : 0);
        g.setColor(Theme.onPiece(color));
        g.drawString(number, (float) (cx - fm.stringWidth(number) / 2.0), (float) ty);
        Shape hit = new Ellipse2D.Double(cx - radius * 1.3, cy - radius * 1.3, radius * 2.6, radius * 2.6);
        hits.add(new Hit(hit, player.id(), piece.id(),
            player.name() + ", piece " + number + (!movable ? "" : snapshot.phase() == TurnPhase.AWAITING_SURPRISE_TARGET ? " – click to send it back" : " – can move") + (piece.inCastle() ? " (in the castle)" : ""), movable));
    }
}
