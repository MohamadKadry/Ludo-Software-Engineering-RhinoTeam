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
 * Pieces are drawn as crowned soldiers ({@link SoldierPiece}); the jewel on each crown has a different
 * shape per colour (circle, square, diamond, triangle) so players can be told apart without colour.
 * Movable pieces get a pulsing ring.
 *
 * <p>Look: "Felt Table" - cream tiles laid on green felt inside a wooden frame with a brass edge.
 */
public final class BoardPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    static final Color FELT_LIGHT = new Color(0x1E6B4A), FELT_DARK = new Color(0x0F3D2A), WOOD = new Color(0x5A3B22),
        WOOD_DARK = new Color(0x3B2616), BRASS = new Color(0xB08D3C), BRASS_LIGHT = new Color(0xE2C27A),
        TILE = new Color(0xF6F0DC), TILE_EDGE = new Color(176, 141, 60, 115), INK = new Color(0x1D2433);
    private GameSnapshot snapshot;
    @SuppressWarnings("unused")

    private final BiConsumer<Integer, Integer> selection;
    private transient List<Hit> hits = new ArrayList<>();
    private record Hit(Shape shape, int player, int piece, String text, boolean movable) { }
    /** A special square (or the finish) that explains itself on hover. */
    private record SquareHit(Shape shape, Cell cell, String text) { }
    private transient List<SquareHit> squareHits = new ArrayList<>();
    private transient Cell hovered;
    private int preview = -1;

    void previewPiece(int id) {
        if (snapshot == null || paused || snapshot.phase() != TurnPhase.AWAITING_SELECTION
                || !snapshot.availablePieces().contains(id)) id = -1;
        if (preview != id) { preview = id; repaint(); }
    }
    private final javax.swing.Timer pulse;
    private float phase;
    /** True after a quiet spell: the pieces the player can move send out a brass ripple (see IdleHint). */
    private boolean idleHint;
    private boolean symbols;

    void setSymbols(boolean enabled) { symbols = enabled; repaint(); }

    static void badge(Graphics2D g, PlayerColor color, double x, double y, double r) {
        var disc = new Ellipse2D.Double(x-r, y-r, 2*r, 2*r);
        g.setColor(Color.WHITE); g.fill(disc);
        g.setColor(INK); g.setStroke(new BasicStroke(1f)); g.draw(disc);
        g.fill(SoldierPiece.jewel(color, x, y, r*.71));
    }
    /** Pieces walking square by square to their new place; empty when nothing moves. */
    private final transient List<Walk> walks = new ArrayList<>();
    private final javax.swing.Timer walker;
    private boolean animated = true;
    /** Actions waiting for the current walk to end (for example opening the question window). */
    private final transient List<Runnable> afterWalk = new ArrayList<>();

    public BoardPanel(BiConsumer<Integer, Integer> selection) {
        this.selection = selection; setName("board"); setOpaque(false);
        setPreferredSize(new Dimension(620, 620)); setMinimumSize(new Dimension(300, 300));
        getAccessibleContext().setAccessibleName("Ludo board; the numbered piece buttons in the side panel also select pieces");
        ToolTipManager.sharedInstance().registerComponent(this);
        pulse = new javax.swing.Timer(40, e -> { phase = (phase + 0.04f) % 1f; repaint(); });
        walker = new javax.swing.Timer(15, e -> {
            long now = System.currentTimeMillis();
            walks.removeIf(w -> now >= w.end());
            if (walks.isEmpty()) { ((javax.swing.Timer) e.getSource()).stop(); settle(); }
            repaint();
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (paused || snapshot == null || snapshot.phase() == TurnPhase.AWAITING_SHIELD) return;
                for (int i = hits.size() - 1; i >= 0; i--) {
                    Hit hit = hits.get(i);
                    if (hit.shape.contains(e.getPoint())) { selection.accept(hit.player, hit.piece); return; }
                }
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                int candidate = -1;
                for (int i = hits.size() - 1; i >= 0; i--) {
                    Hit hit = hits.get(i);
                    if (hit.shape.contains(e.getPoint())) { if (hit.movable) candidate = hit.piece; break; }
                }
                boolean over = candidate >= 0;
                previewPiece(candidate);
                setCursor(Cursor.getPredefinedCursor(over ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                Cell now = null;
                for (SquareHit sq : squareHits) if (sq.shape.contains(e.getPoint())) { now = sq.cell; break; }
                if (!Objects.equals(now, hovered)) { hovered = now; repaint(); }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) { previewPiece(-1); if (hovered != null) { hovered = null; repaint(); } }
        });
        addHierarchyListener(e -> { if (!isShowing()) pulse.stop(); else updatePulse(); });
    }

    /** For tests: the click areas of one player's pieces, as last painted. */
    List<Rectangle> pieceBounds(int player) {
        return hits.stream().filter(h -> h.player == player).map(h -> h.shape.getBounds()).toList();
    }

    public void display(GameSnapshot snapshot) {
        GameSnapshot before = this.snapshot;
        this.snapshot = snapshot;
        preview = -1;
        walks.clear();
        if (animated && isShowing() && before != null && snapshot != null && before.board() == snapshot.board()) planWalks(before, snapshot);
        if (walks.isEmpty()) { walker.stop(); settle(); } else if (!walker.isRunning()) walker.start();
        updatePulse(); repaint();
    }

    /** Turns the "your move" ripple around the movable pieces on or off. */
    void setIdleHint(boolean on) {
        if (idleHint == on) return;
        idleHint = on;
        repaint();
    }

    boolean idleHint() { return idleHint; }

    private boolean paused;

    /** Covers the board with a "Paused" sign and ignores clicks on pieces until Resume. */
    void setPaused(boolean on) {
        if (paused == on) return;
        paused = on;
        preview = -1;
        repaint();
    }

    @Override public void paint(Graphics graphics) {
        super.paint(graphics);
        if (!paused) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(10, 22, 16, 170));
        g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 30, 30));
        int w = 300, h = 120, x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
        Shape card = new RoundRectangle2D.Float(x, y, w, h, 18, 18);
        g.setColor(Theme.PANEL); g.fill(card);
        g.setColor(Theme.BRASS_LIGHT); g.setStroke(new BasicStroke(1.5f)); g.draw(card);
        // two pause bars, then the words
        g.setColor(Theme.TEXT);
        g.fill(new RoundRectangle2D.Float(x + 30, y + 36, 12, 48, 4, 4));
        g.fill(new RoundRectangle2D.Float(x + 50, y + 36, 12, 48, 4, 4));
        g.setFont(Fonts.ui(Fonts.Weight.BOLD, 26f));
        g.drawString("Paused", x + 86, y + 62);
        g.setColor(Theme.MUTED); g.setFont(Fonts.ui(Fonts.Weight.REGULAR, 13f));
        g.drawString("Press Resume to go on", x + 88, y + 86);
        g.dispose();
    }

    /** Runs {@code action} once every piece has arrived: now if nothing is walking. */
    public void whenSettled(Runnable action) {
        if (walks.isEmpty()) action.run(); else afterWalk.add(action);
    }

    private void settle() {
        if (afterWalk.isEmpty()) return;
        List<Runnable> ready = List.copyOf(afterWalk);
        afterWalk.clear();
        SwingUtilities.invokeLater(() -> ready.forEach(Runnable::run));
    }

    /** Turns piece movement animation on or off (on by default). */
    public void setAnimated(boolean animated) { this.animated = animated; if (!animated) { walks.clear(); walker.stop(); settle(); } }
    /** For tests: whether a piece is still walking. */
    public boolean animating() { return !walks.isEmpty(); }

    // ------------------------------------------------------------------ movement animation

    private static final long STEP_MS = 120, MAX_WALK_MS = 1700, SLIDE_MS = 380;

    /** One piece walking through board points (in square units); a hop per step, a straight slide to/from the castle. */
    private record Walk(int player, int piece, List<Point2D> points, List<Boolean> hop, long start, long stepMs) {
        long end() { return start + stepMs * (points.size() - 1); }
        Point2D at(long now, double[] lift) {
            if (now <= start || points.size() == 1) { lift[0] = 0; return points.get(0); }
            double steps = (now - start) / (double) stepMs;
            int i = (int) Math.min(points.size() - 2, Math.floor(steps));
            double f = Math.min(1, steps - i), ease = f * f * (3 - 2 * f);
            Point2D a = points.get(i), b = points.get(i + 1);
            lift[0] = hop.get(i) ? Math.sin(Math.PI * f) : 0;
            return new Point2D.Double(a.getX() + (b.getX() - a.getX()) * ease, a.getY() + (b.getY() - a.getY()) * ease);
        }
    }

    private void planWalks(GameSnapshot before, GameSnapshot after) {
        long now = System.currentTimeMillis(), moverEnd = now;
        int mover = before.currentPlayer();
        List<int[]> others = new ArrayList<>();
        for (GameSnapshot.PlayerView player : after.players())
            for (GameSnapshot.PieceView piece : player.pieces()) {
                int from = before.players().get(player.id()).pieces().get(piece.id()).progress(), to = piece.progress();
                if (from == to) continue;
                if (player.id() == mover) moverEnd = Math.max(moverEnd, addWalk(player, piece.id(), from, to, now));
                else others.add(new int[]{player.id(), piece.id(), from, to});
            }
        for (int[] o : others) addWalk(after.players().get(o[0]), o[1], o[2], o[3], moverEnd + 60);   // knocked back after the mover lands
    }

    private long addWalk(GameSnapshot.PlayerView player, int piece, int from, int to, long start) {
        List<Point2D> points = new ArrayList<>(); List<Boolean> hop = new ArrayList<>();
        points.add(unitPoint(player, piece, from));
        if (from < 0 || to < 0) {   // into or out of the castle: one slide
            points.add(unitPoint(player, piece, to)); hop.add(false);
            walks.add(new Walk(player.id(), piece, points, hop, start, SLIDE_MS));
            return start + SLIDE_MS;
        }
        int dir = Integer.signum(to - from);
        for (int k = from + dir; k != to + dir; k += dir) { points.add(unitPoint(player, piece, k)); hop.add(true); }
        long step = Math.min(STEP_MS, MAX_WALK_MS / Math.max(1, points.size() - 1));
        walks.add(new Walk(player.id(), piece, points, hop, start, step));
        return start + step * (points.size() - 1);
    }

    /** Centre of a piece's place for a progress value, in square units from the board's top-left corner. */
    private Point2D unitPoint(GameSnapshot.PlayerView player, int piece, int progress) {
        if (progress < 0) return castleCenter(player.color(), piece, 0, 0, 1);
        if (progress == snapshot.board().finishProgress(player.color())) return finishSpot(player, piece, 0, 0, 1);
        Cell c = snapshot.board().pieceSquare(player.color(), progress).cell();
        return new Point2D.Double(c.column() + 0.5, c.row() + 0.5);
    }

    private Walk walkOf(int player, int piece) {
        for (Walk w : walks) if (w.player() == player && w.piece() == piece) return w;
        return null;
    }

    private void updatePulse() {
        boolean any = snapshot != null && (!snapshot.availablePieces().isEmpty() && snapshot.phase() == TurnPhase.AWAITING_SELECTION
            || snapshot.phase() == TurnPhase.AWAITING_SURPRISE_TARGET);
        if (any && isShowing()) { if (!pulse.isRunning()) pulse.start(); } else pulse.stop();
    }

    @Override public String getToolTipText(MouseEvent event) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).shape.contains(event.getPoint())) return hits.get(i).text;
        for (SquareHit sq : squareHits) if (sq.shape.contains(event.getPoint())) return sq.text;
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
            for (int i = 8; i >= 1; i--) {   // soft drop shadow under the table
                g.setColor(new Color(0, 0, 0, 18));
                g.fill(new RoundRectangle2D.Float(ox - i + 1, oy + 8 - i + i, size + 2 * i - 2, size + 2 * i - 2, 30, 30));
            }
            float rim = Math.max(6, size * 0.022f);
            g.setPaint(new GradientPaint(ox, oy, WOOD, ox + size, oy + size, WOOD_DARK));
            g.fill(new RoundRectangle2D.Float(ox, oy, size, size, 26, 26));
            g.setColor(BRASS); g.setStroke(new BasicStroke(Math.max(1.5f, rim * 0.28f)));
            g.draw(new RoundRectangle2D.Float(ox + rim * 0.55f, oy + rim * 0.55f, size - rim * 1.1f, size - rim * 1.1f, 20, 20));
            float fx = ox + rim, fy = oy + rim, fs = size - 2 * rim;
            g.setPaint(new RadialGradientPaint(new Point2D.Float(fx + fs * 0.4f, fy + fs * 0.3f), fs * 0.8f,
                new float[]{0f, 1f}, new Color[]{FELT_LIGHT, FELT_DARK}));
            g.fill(new RoundRectangle2D.Float(fx, fy, fs, fs, 16, 16));
            float pad = Math.max(4, fs * 0.012f), u = (fs - 2 * pad) / snapshot.board().gridSize(), bx = fx + pad, by = fy + pad;

            squareHits = new ArrayList<>();
            for (PlayerColor color : PlayerColor.values()) drawCastle(g, color, bx, by, u);
            for (Square square : snapshot.board().route()) drawSquare(g, square, bx, by, u);
            for (PlayerColor color : PlayerColor.values())
                for (Square square : snapshot.board().homePath(color))
                    if (!isFinish(color, square)) drawSquare(g, square, bx, by, u);
            drawCentre(g, bx, by, u);

            hits = new ArrayList<>();
            Map<Cell, List<int[]>> occupied = new LinkedHashMap<>();
            for (GameSnapshot.PlayerView player : snapshot.players()) {
                for (GameSnapshot.PieceView piece : player.pieces()) {
                    if (walkOf(player.id(), piece.id()) != null) continue;   // drawn on top below, on its way
                    if (piece.inCastle()) {
                        Point2D c = castleCenter(player.color(), piece.id(), bx, by, u);
                        drawPiece(g, player, piece, c.getX(), c.getY(), u * 0.36);
                    } else if (piece.progress() == snapshot.board().finishProgress(player.color())) {
                        Point2D c = finishSpot(player, piece.id(), bx, by, u);
                        drawPiece(g, player, piece, c.getX(), c.getY(), u * 0.25);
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
            long now = System.currentTimeMillis();
            double[] lift = new double[1];
            for (Walk w : List.copyOf(walks)) {
                Point2D at = w.at(now, lift);
                double radius = u * 0.36, cx = bx + at.getX() * u, cy = by + at.getY() * u - lift[0] * u * 0.32;
                if (lift[0] > 0) {   // shadow on the table while the piece is in the air
                    g.setColor(new Color(0, 0, 0, (int) (40 + 30 * (1 - lift[0]))));
                    double sw = radius * (1.3 - 0.3 * lift[0]);
                    g.fill(new Ellipse2D.Double(bx + at.getX() * u - sw, by + at.getY() * u + radius * 0.45, 2 * sw, sw * 0.55));
                }
                GameSnapshot.PlayerView p = snapshot.players().get(w.player());
                drawPiece(g, p, p.pieces().get(w.piece()), cx, cy, radius);
            }
            if (preview >= 0 && !paused && walks.isEmpty()) drawPreview(g, bx, by, u);
        } finally { g.dispose(); }
    }

    /** Outline the first landing, including release and finish, without covering an occupant. */
    private void drawPreview(Graphics2D g, float bx, float by, float u) {
        var player = snapshot.players().get(snapshot.currentPlayer());
        var piece = player.pieces().get(preview);
        if (piece.landing() == null) return;
        Point2D to = unitPoint(player, preview, piece.landing());
        double x = bx + to.getX() * u, y = by + to.getY() * u;
        double r = u * .48;
        Shape marker = new RoundRectangle2D.Double(x-r, y-r, 2*r, 2*r, u*.28, u*.28);
        g.setStroke(new BasicStroke(Math.max(4f, u*.18f)));
        g.setColor(Theme.BOARD_INK);
        g.draw(marker);
        g.setStroke(new BasicStroke(Math.max(2f, u*.09f)));
        g.setColor(new Color(0xffda68));
        g.draw(marker);
        // A contrasting pointer above the target, flipped at the top edge.
        double side = to.getY() < 1 ? 1 : -1;
        Path2D tip = new Path2D.Double();
        tip.moveTo(x, y + side*r);
        tip.lineTo(x - u*.23, y + side*u*.78);
        tip.lineTo(x + u*.23, y + side*u*.78);
        tip.closePath();
        g.setColor(Theme.BOARD_INK); g.draw(tip);
        g.setColor(new Color(0xffda68)); g.fill(tip);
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
            g.setColor(BRASS_LIGHT); g.setStroke(new BasicStroke(Math.max(2.5f, u * 0.1f)));
            g.draw(new RoundRectangle2D.Float(x + inset - u * 0.06f, y + inset - u * 0.06f, side - 2 * inset + u * 0.12f, side - 2 * inset + u * 0.12f, u * 0.7f, u * 0.7f));
        }
        RoundRectangle2D.Float keep = new RoundRectangle2D.Float(x + inset, y + inset, side - 2 * inset, side - 2 * inset, u * 0.7f, u * 0.7f);
        g.setColor(new Color(0, 0, 0, 70));
        g.fill(new RoundRectangle2D.Float(x + inset, y + inset + u * 0.1f, side - 2 * inset, side - 2 * inset, u * 0.7f, u * 0.7f));
        g.setPaint(new RadialGradientPaint(new Point2D.Float(x + side * 0.3f, y + side * 0.2f), side * 0.9f,
            new float[]{0f, 1f}, new Color[]{Theme.piece(color), Theme.deep(color)}));
        g.fill(keep);
        g.setColor(BRASS); g.setStroke(new BasicStroke(Math.max(1.5f, u * 0.07f))); g.draw(keep);
        RoundRectangle2D.Float court = new RoundRectangle2D.Float(x + 0.75f * u, y + 1.15f * u, 4.5f * u, 4.3f * u, u * 0.6f, u * 0.6f);
        g.setColor(TILE); g.fill(court);
        g.setPaint(new GradientPaint(0, court.y, new Color(0, 0, 0, 60), 0, court.y + u * 0.5f, new Color(0, 0, 0, 0)));
        g.fill(court);   // inner shadow at the top of the courtyard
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
        if (symbols) badge(g, color, x + side/2, y + 3.3*u, u*.49);

        for (int k = 0; k < 4; k++) {
            Point2D c = castleCenter(color, k, bx, by, u);
            float r = u * 0.42f;
            g.setColor(TILE_EDGE);
            g.setStroke(new BasicStroke(Math.max(1.2f, u * 0.05f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{u * 0.12f, u * 0.12f}, 0f));
            g.draw(new Ellipse2D.Double(c.getX() - r, c.getY() - r, 2 * r, 2 * r));
        }
    }

    private Point2D castleCenter(PlayerColor color, int piece, float bx, float by, float u) {
        int[] o = castleOrigin(color);
        return new Point2D.Double(bx + (o[0] + 1.95 + (piece % 2) * 2.1) * u, by + (o[1] + 2.25 + (piece / 2) * 2.1) * u);
    }

    private boolean isFinish(PlayerColor color, Square square) {
        return square.equals(snapshot.board().atProgress(color, snapshot.board().finishProgress(color)));
    }

    /** Unit vector from the centre towards this colour's finish square: (-1,0) left, (0,-1) top, ... */
    private int[] finishSide(PlayerColor color) {
        Cell f = snapshot.board().atProgress(color, snapshot.board().finishProgress(color)).cell();
        int middle = snapshot.board().gridSize() / 2;
        return new int[]{Integer.signum(f.column() - middle), Integer.signum(f.row() - middle)};
    }

    /** Wedge of the Home medallion for a colour: the triangle on its finish side. */
    private Shape wedge(PlayerColor color, float bx, float by, float u) {
        int middle = snapshot.board().gridSize() / 2;
        float l = bx + (middle - 1) * u, t = by + (middle - 1) * u, r = l + 3 * u, b = t + 3 * u, cx = l + 1.5f * u, cy = t + 1.5f * u;
        int[] d = finishSide(color);
        Path2D p = new Path2D.Float();
        if (d[0] < 0) { p.moveTo(l, t); p.lineTo(l, b); }
        else if (d[0] > 0) { p.moveTo(r, t); p.lineTo(r, b); }
        else if (d[1] < 0) { p.moveTo(l, t); p.lineTo(r, t); }
        else { p.moveTo(l, b); p.lineTo(r, b); }
        p.lineTo(cx, cy); p.closePath();
        return p;
    }

    /** Where finished piece {@code id} stands: four places in a row along the outer edge of its wedge. */
    private Point2D finishSpot(GameSnapshot.PlayerView player, int id, float bx, float by, float u) {
        int middle = snapshot.board().gridSize() / 2;
        double cx = bx + (middle + 0.5) * u, cy = by + (middle + 0.5) * u;
        int[] d = finishSide(player.color());
        int slot = 0;   // finished pieces fill the places in piece order, so the row has no gaps
        for (GameSnapshot.PieceView p : player.pieces())
            if (p.id() < id && p.progress() == snapshot.board().finishProgress(player.color())) slot++;
        if (d[0] != 0) {   // left/right wedge: a 2x2 group, so the tall soldiers don't stand on each other
            boolean outer = (slot % 2 == 0) == (d[0] < 0);   // reads 1 2 / 3 4 from left to right on both sides
            double out = (outer ? 1.2 : 0.78) * u, along = (slot / 2 - 0.5) * 0.66 * u;
            return new Point2D.Double(cx + d[0] * out, cy + along);
        }
        double along = (slot - 1.5) * 0.43 * u, out = 1.1 * u;   // top/bottom wedge: a row of four inside the wedge
        return new Point2D.Double(cx + along, cy + d[1] * out);
    }

    private void drawCentre(Graphics2D g, float bx, float by, float u) {
        // The Home medallion covers the centre 3x3 block. Each colour's finish square is its wedge,
        // so all four finished soldiers of a team stand there side by side.
        int middle = snapshot.board().gridSize() / 2;
        float l = bx + (middle - 1) * u, t = by + (middle - 1) * u, side = 3 * u, m = u * 0.06f;
        RoundRectangle2D.Float plate = new RoundRectangle2D.Float(l + m, t + m, side - 2 * m, side - 2 * m, u * 0.5f, u * 0.5f);
        g.setColor(new Color(0, 0, 0, 80));
        g.fill(new RoundRectangle2D.Float(l + m, t + m + u * 0.08f, side - 2 * m, side - 2 * m, u * 0.5f, u * 0.5f));
        Shape oldClip = g.getClip(); g.clip(plate);
        for (PlayerColor color : PlayerColor.values()) {
            Shape w = wedge(color, bx, by, u);
            g.setPaint(new GradientPaint(l, t, Theme.piece(color), l + side, t + side, Theme.deep(color)));
            g.fill(w);
            g.setColor(new Color(255, 255, 255, 60)); g.setStroke(new BasicStroke(Math.max(1f, u * 0.03f))); g.draw(w);
        }
        g.setClip(oldClip);
        g.setColor(BRASS); g.setStroke(new BasicStroke(Math.max(2f, u * 0.09f))); g.draw(plate);
        float cx = l + side / 2, cy = t + side / 2, r = u * 0.34f;
        g.setColor(BRASS); g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
        g.setColor(BRASS_LIGHT); g.fill(star(cx, cy, r * 0.7f, r * 0.3f));

        for (PlayerColor color : PlayerColor.values()) {
            GameSnapshot.PlayerView owner = snapshot.players().stream().filter(p -> p.color() == color).findFirst().orElse(null);
            String who = owner == null ? color.label() : owner.name();
            long home = owner == null ? 0 : owner.pieces().stream()
                .filter(p -> p.progress() == snapshot.board().finishProgress(color)).count();
            Cell cell = snapshot.board().atProgress(color, snapshot.board().finishProgress(color)).cell();
            String text = "Home for " + who + ": " + home + " of 4 soldiers have finished. A piece must land here with an exact roll.";
            if (hovered != null && hovered.equals(cell)) {
                Shape w = wedge(color, bx, by, u);
                g.setColor(new Color(255, 255, 255, 70)); g.fill(w);
            }
            squareHits.add(new SquareHit(wedge(color, bx, by, u), cell, text));
        }
    }

    private void drawSquare(Graphics2D g, Square square, float bx, float by, float u) {
        float x = bx + square.cell().column() * u, y = by + square.cell().row() * u;
        PlayerColor color = square.color();
        Color fill = switch (square.type()) {
            case HOME -> Theme.tint(color);
            case START -> Theme.piece(color);
            case QUESTION -> switch (square.questionDifficulty()) {
                case EASY -> Theme.piece(PlayerColor.GREEN);
                case MEDIUM -> Theme.piece(PlayerColor.YELLOW);
                case HARD -> Theme.piece(PlayerColor.RED);
            };
            case SURPRISE -> INK;
            default -> TILE;
        };
        float gap = Math.max(1f, u * 0.05f), arc = u * 0.24f;
        RoundRectangle2D.Float tile = new RoundRectangle2D.Float(x + gap, y + gap, u - 2 * gap, u - 2 * gap, arc, arc);
        g.setColor(new Color(0, 0, 0, 55)); g.fill(new RoundRectangle2D.Float(x + gap, y + gap + u * 0.04f, u - 2 * gap, u - 2 * gap, arc, arc));
        g.setColor(fill); g.fill(tile);
        boolean brassEdge = square.type() == SquareType.START || square.type() == SquareType.QUESTION || square.type() == SquareType.SURPRISE;
        g.setColor(brassEdge ? BRASS : TILE_EDGE); g.setStroke(new BasicStroke(brassEdge ? Math.max(1.2f, u * 0.05f) : 1f)); g.draw(tile);
        String about = describe(square);
        if (about != null) {
            squareHits.add(new SquareHit(new Rectangle2D.Float(x, y, u, u), square.cell(), about));
            if (square.cell().equals(hovered)) {   // lift the hovered square: brighter, with a brass glow
                g.setColor(new Color(255, 255, 255, 90)); g.fill(tile);
                for (int i = 3; i >= 1; i--) {
                    g.setColor(new Color(BRASS_LIGHT.getRed(), BRASS_LIGHT.getGreen(), BRASS_LIGHT.getBlue(), 120 / i));
                    g.setStroke(new BasicStroke(Math.max(1.5f, u * 0.05f) + i * 2.2f));
                    g.draw(tile);
                }
                g.setColor(BRASS_LIGHT); g.setStroke(new BasicStroke(Math.max(2f, u * 0.08f))); g.draw(tile);
            }
        }
        float cx = x + u / 2, cy = y + u / 2;
        if (symbols && square.type() == SquareType.HOME) badge(g, color, cx, cy, u*.29);
        if (symbols && (square.type() == SquareType.START || square.type() == SquareType.ARROW))
            badge(g, color, x + u*.23, y + u*.23, u*.17);
        switch (square.type()) {
            case START -> {
                g.setColor(Theme.onPiece(color));
                g.setFont(Fonts.ui(Fonts.Weight.BOLD, Math.max(10f, u * 0.56f)));
                FontMetrics fm = g.getFontMetrics();
                g.drawString("#", cx - fm.stringWidth("#") / 2f, cy + (fm.getAscent() - fm.getDescent()) / 2f);
            }
            case PROTECTED -> { g.setColor(BRASS); g.fill(star(cx, cy, u * 0.33f, u * 0.15f)); }
            case ARROW -> {
                int middle = snapshot.board().gridSize() / 2;
                int dx = middle - square.cell().column(), dy = middle - square.cell().row();
                double angle = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 0 : Math.PI)
                                                          : (dy > 0 ? Math.PI / 2 : -Math.PI / 2);
                g.setColor(Theme.piece(color));
                g.fill(arrow(cx, cy, u * 0.34f, angle));
            }
            case QUESTION, SURPRISE -> {
                String symbol = square.type() == SquareType.QUESTION
                    ? (symbols ? "?" + square.questionDifficulty().name().charAt(0) : "?") : "!";
                g.setFont(Fonts.ui(Fonts.Weight.BOLD, Math.max(10f, u * 0.56f)));
                boolean darkInk = square.type() == SquareType.QUESTION && square.questionDifficulty() == Difficulty.MEDIUM;
                g.setColor(square.type() == SquareType.SURPRISE ? BRASS_LIGHT : darkInk ? INK : Color.WHITE);
                FontMetrics fm = g.getFontMetrics();
                g.drawString(symbol, cx - fm.stringWidth(symbol) / 2f, cy + (fm.getAscent() - fm.getDescent()) / 2f);
            }
            default -> { }
        }
    }

    /** What a special square does, for its tooltip; null for a plain path square. */
    private String describe(Square square) {
        String team = square.color() == null ? "" : square.color().label();
        return switch (square.type()) {
            case START -> team + " start square: a piece leaves the castle here on a 6. Pieces here cannot be captured.";
            case PROTECTED -> "Safe square: pieces here cannot be captured.";
            case ARROW -> team + " turns here into its home path.";
            case HOME -> team + " home path: only " + team + " pieces go here, and they cannot be captured.";
            case QUESTION -> switch (square.questionDifficulty()) {
                case EASY -> "Easy question: a correct answer moves you 1 step forward, a wrong one 1 step back.";
                case MEDIUM -> "Medium question: a correct answer moves you 2 steps forward, a wrong one 2 steps back.";
                case HARD -> "Hard question: a correct answer moves you 3 steps forward, a wrong one 3 steps back.";
            };
            case SURPRISE -> "Surprise square: something unexpected happens when you land here. Pieces here cannot be captured.";
            default -> null;
        };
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

    private void drawPiece(Graphics2D g, GameSnapshot.PlayerView player, GameSnapshot.PieceView piece, double cx, double cy, double radius) {
        boolean movable = !player.computer() && player.id() == snapshot.currentPlayer() && snapshot.phase() == TurnPhase.AWAITING_SELECTION
            && snapshot.availablePieces().contains(piece.id())
            || snapshot.phase() == TurnPhase.AWAITING_SURPRISE_TARGET && snapshot.surpriseTargets().contains(new PieceRef(player.id(), piece.id()));
        PlayerColor color = player.color();
        if (movable) {
            double wave = (Math.sin(phase * Math.PI * 2) + 1) / 2;   // 0..1
            double ring = radius * (1.6 + 0.16 * wave);
            g.setColor(new Color(0xFF, 0xF4, 0xC8, (int) (110 + 90 * (1 - wave))));   // light glow keeps the soldier readable
            g.fill(new Ellipse2D.Double(cx - ring - 2, cy - ring - 2, 2 * ring + 4, 2 * ring + 4));
            g.setColor(Theme.BOARD_INK); g.setStroke(new BasicStroke((float) Math.max(2.2, radius * 0.16)));
            g.draw(new Ellipse2D.Double(cx - ring, cy - ring, 2 * ring, 2 * ring));
            g.setColor(Color.WHITE); g.setStroke(new BasicStroke((float) Math.max(1.4, radius * 0.08)));
            g.draw(new Ellipse2D.Double(cx - ring + 2.5, cy - ring + 2.5, 2 * ring - 5, 2 * ring - 5));
            if (idleHint) {
                // "Your move": a brass ring grows out of the piece and fades, once a second, and the piece flashes.
                double ripple = radius * (1.7 + 1.3 * phase);
                int fade = Math.round(235 * (1 - phase));
                Ellipse2D wave2 = new Ellipse2D.Double(cx - ripple, cy - ripple, 2 * ripple, 2 * ripple);
                g.setColor(new Color(0x2A, 0x2F, 0x3A, fade));   // dark edge: visible on every castle colour
                g.setStroke(new BasicStroke((float) Math.max(4, radius * 0.3)));
                g.draw(wave2);
                g.setColor(new Color(0xF7, 0xD4, 0x6A, fade));   // brass centre line
                g.setStroke(new BasicStroke((float) Math.max(2, radius * 0.14)));
                g.draw(wave2);
                g.setColor(new Color(0xFF, 0xF4, 0xC8, (int) (120 * (1 - wave))));
                g.fill(new Ellipse2D.Double(cx - ring, cy - ring, 2 * ring, 2 * ring));
            }
        }
        String number = Integer.toString(piece.id() + 1);
        SoldierPiece.paint(g, color, cx, cy - radius * 0.12, radius, piece.id() + 1);
        if (symbols) badge(g, color, cx + radius*.72, cy - radius*.8, Math.max(4, radius*.61));
        double h = SoldierPiece.height(radius);
        Shape hit = new RoundRectangle2D.Double(cx - radius * 1.3, cy - radius * 0.12 - h / 2, radius * 2.6, h, radius, radius);
        hits.add(new Hit(hit, player.id(), piece.id(),
            player.name() + ", piece " + number + (!movable ? "" : snapshot.phase() == TurnPhase.AWAITING_SURPRISE_TARGET ? " – click to send it back" : " – can move") + (piece.inCastle() ? " (in the castle)" : ""), movable));
    }
}
