package View;

import Model.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.function.BiConsumer;

/** Paints the model topology; no movement or turn decisions are made here. */
public final class BoardPanel extends JPanel {
    private GameSnapshot snapshot;
    private final BiConsumer<Integer, Integer> selection;
    private final List<Hit> hits = new ArrayList<>();
    private record Hit(Shape shape, int player, int piece, String text) { }
    public BoardPanel(BiConsumer<Integer, Integer> selection) {
        this.selection = selection; setName("board"); setBackground(Color.WHITE);
        setPreferredSize(new Dimension(660, 660)); setMinimumSize(new Dimension(300, 300));
        getAccessibleContext().setAccessibleName("Ludo board; numbered piece buttons are also available in the side panel");
        ToolTipManager.sharedInstance().registerComponent(this);
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                for (int i = hits.size() - 1; i >= 0; i--) {
                    Hit hit = hits.get(i);
                    if (hit.shape.contains(e.getPoint())) { selection.accept(hit.player, hit.piece); return; }
                }
            }
        });
    }
    public void display(GameSnapshot snapshot) { this.snapshot = snapshot; repaint(); }
    @Override public String getToolTipText(MouseEvent event) {
        for (Hit hit : hits) if (hit.shape.contains(event.getPoint())) return hit.text;
        return "Select a highlighted piece after rolling. The numbered buttons also select pieces.";
    }
    @Override protected void paintComponent(Graphics original) {
        super.paintComponent(original); if (snapshot == null) return;
        Graphics2D g = (Graphics2D) original.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int size = Math.max(1, Math.min(getWidth() - 28, getHeight() - 28));
            double unit = size / (double)snapshot.board().gridSize(); int ox = (getWidth() - size) / 2, oy = (getHeight() - size) / 2;
            int offset = (snapshot.board().gridSize()-15)/2;
            for (PlayerColor color : PlayerColor.values()) drawCastle(g, color, ox, oy, unit);
            g.setColor(new Color(235, 238, 247)); g.fillRect(ox + (int)((6 + offset) * unit), oy + (int)((6 + offset) * unit), (int)(3 * unit), (int)(3 * unit));
            for (Square square : snapshot.board().route()) drawSquare(g, square, ox, oy, unit);
            for (PlayerColor color : PlayerColor.values())
                for (Square square : snapshot.board().homePath(color)) drawSquare(g, square, ox, oy, unit);
            hits.clear();
            Map<Cell, List<int[]>> occupied = new LinkedHashMap<>();
            for (GameSnapshot.PlayerView player : snapshot.players()) {
                for (GameSnapshot.PieceView piece : player.pieces()) {
                    if (piece.inCastle()) drawPiece(g, player, piece, castleCenter(player.color(), piece.id(), ox, oy, unit), unit * .30);
                    else occupied.computeIfAbsent(snapshot.board().pieceSquare(player.color(), piece.progress()).cell(), k -> new ArrayList<>())
                        .add(new int[]{player.id(), piece.id()});
                }
            }
            for (var entry : occupied.entrySet()) {
                Cell cell = entry.getKey(); List<int[]> pieces = entry.getValue();
                int count = pieces.size(), cols = (int)Math.ceil(Math.sqrt(count)), rows = (int)Math.ceil(count / (double)cols);
                double radius = count == 1 ? unit * .33 : Math.min(unit / (2.0 * cols), unit / (2.0 * rows)) * .85;
                for (int i = 0; i < count; i++) {
                    int[] ids = pieces.get(i); GameSnapshot.PlayerView p = snapshot.players().get(ids[0]);
                    Point center = new Point((int)(ox + (cell.column() + (i % cols + .5) / cols) * unit),
                        (int)(oy + (cell.row() + (i / cols + .5) / rows) * unit));
                    drawPiece(g, p, p.pieces().get(ids[1]), center, radius);
                }
            }
        } finally { g.dispose(); }
    }
    private void drawCastle(Graphics2D g, PlayerColor color, int ox, int oy, double unit) {
        int offset = (snapshot.board().gridSize()-15)/2;
        boolean advanced = offset > 0;
        int col = offset + ((advanced ? color == PlayerColor.GREEN || color == PlayerColor.YELLOW : color == PlayerColor.YELLOW || color == PlayerColor.BLUE) ? 9 : 0);
        int row = offset + ((advanced ? color == PlayerColor.BLUE || color == PlayerColor.YELLOW : color == PlayerColor.RED || color == PlayerColor.BLUE) ? 9 : 0);
        Color ink = new Color(color.rgb());
        int x = ox + (int)(col * unit), y = oy + (int)(row * unit), side = (int)((6 + offset) * unit);
        g.setColor(ink); g.fillRoundRect(x, y, side, side, 18, 18);
        g.setColor(Color.WHITE); g.fillRoundRect(x + (int)(unit * .55), y + (int)(unit * .55), (int)(4.9 * unit), (int)(4.9 * unit), 14, 14);
        g.setColor(ink); g.setFont(new Font("Segoe UI", Font.BOLD, Math.max(10, (int)(unit * .35))));
        String text = snapshot.players().stream().filter(p -> p.color() == color).map(GameSnapshot.PlayerView::name).findFirst().orElse("Unused " + color.label());
        // Fit long names without changing or truncating the model's value.
        FontMetrics fm = g.getFontMetrics();
        while (fm.stringWidth(text) > side - unit && text.length() > 3) { text = text.substring(0, text.length() - 2) + "…"; }
        g.drawString(text, x + (int)(unit * .7), y + (int)(unit * 1.15));
    }
    private Point castleCenter(PlayerColor color, int piece, int ox, int oy, double unit) {
        int offset = (snapshot.board().gridSize()-15)/2;
        boolean advanced = offset > 0;
        int col = offset + ((advanced ? color == PlayerColor.GREEN || color == PlayerColor.YELLOW : color == PlayerColor.YELLOW || color == PlayerColor.BLUE) ? 9 : 0);
        int row = offset + ((advanced ? color == PlayerColor.BLUE || color == PlayerColor.YELLOW : color == PlayerColor.RED || color == PlayerColor.BLUE) ? 9 : 0);
        return new Point((int)(ox + (col + 2 + (piece % 2) * 2) * unit), (int)(oy + (row + 2.25 + (piece / 2) * 2) * unit));
    }
    private void drawSquare(Graphics2D g, Square square, int ox, int oy, double unit) {
        int x = ox + (int)(square.cell().column() * unit), y = oy + (int)(square.cell().row() * unit);
        int right = ox + (int)((square.cell().column() + 1) * unit), bottom = oy + (int)((square.cell().row() + 1) * unit);
        Color color = square.color() == null ? Theme.INK : new Color(square.color().rgb());
        g.setColor(switch(square.type()) { case HOME, START -> blend(color); case QUESTION -> switch(square.questionDifficulty()){case EASY -> new Color(76,175,80);case MEDIUM -> new Color(255,213,79);case HARD -> new Color(239,83,80);}; case SURPRISE -> new Color(206,147,216); default -> Color.WHITE; });
        g.fillRect(x, y, right - x, bottom - y); g.setColor(new Color(159, 169, 186)); g.drawRect(x, y, right - x, bottom - y);
        String symbol = switch (square.type()) {
            case START -> "#"; case PROTECTED -> "★"; case QUESTION -> "?"; case SURPRISE -> "!";
            case ARROW -> { int mid=snapshot.board().gridSize()/2; int dx=mid-square.cell().column(), dy=mid-square.cell().row(); yield Math.abs(dx)>Math.abs(dy)?(dx>0?"→":"←"):(dy>0?"↓":"↑"); }
            case HOME -> "·"; default -> "";
        };
        g.setColor(color); g.setFont(new Font("Segoe UI Symbol", Font.BOLD, Math.max(12, (int)(unit * .6))));
        FontMetrics fm = g.getFontMetrics(); g.drawString(symbol, x + (right - x - fm.stringWidth(symbol)) / 2, y + (bottom - y + fm.getAscent() - fm.getDescent()) / 2);
    }
    private void drawPiece(Graphics2D g, GameSnapshot.PlayerView player, GameSnapshot.PieceView piece, Point center, double radius) {
        boolean active = player.id() == snapshot.currentPlayer() && snapshot.availablePieces().contains(piece.id());
        if (active) { g.setColor(new Color(246, 187, 49)); g.fillOval((int)(center.x - radius - 4), (int)(center.y - radius - 4), (int)(radius * 2 + 8), (int)(radius * 2 + 8)); }
        Shape shape = new java.awt.geom.Ellipse2D.Double(center.x - radius, center.y - radius, radius * 2, radius * 2);
        g.setColor(new Color(player.color().rgb())); g.fill(shape); g.setColor(Color.WHITE); g.setStroke(new BasicStroke(1.5f)); g.draw(shape);
        String number = Integer.toString(piece.id() + 1); g.setFont(new Font("Segoe UI", Font.BOLD, Math.max(9, (int)radius)));
        FontMetrics fm = g.getFontMetrics(); g.drawString(number, center.x - fm.stringWidth(number) / 2, center.y + (fm.getAscent() - fm.getDescent()) / 2);
        hits.add(new Hit(shape, player.id(), piece.id(), player.name() + ", piece " + number + (active ? " - available" : "")));
    }
    private Color blend(Color color) { return new Color((color.getRed() + 510) / 3, (color.getGreen() + 510) / 3, (color.getBlue() + 510) / 3); }
}
