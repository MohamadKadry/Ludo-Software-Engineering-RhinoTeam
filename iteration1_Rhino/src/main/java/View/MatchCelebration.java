package View;

import Model.GameSnapshot;
import Model.PlayerColor;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The end-of-match celebration: a podium for the top three, a compliment for every player,
 * the match time and confetti that falls for a few seconds. Shown inside the "Match complete" window.
 */
final class MatchCelebration extends JPanel {
    private static final long serialVersionUID = 1L;

    /** One line of the final ranking. */
    record Place(int place, String name, PlayerColor color, String compliment) { }

    static final String[] COMPLIMENTS = {
        "Champion of the table!",
        "So close – a brilliant race!",
        "A strong finish – well played!",
        "Good game – the next one is yours!"
    };
    static final Color GOLD = new Color(0xE2C27A), SILVER = new Color(0xC9CED6), BRONZE = new Color(0xC98B55);

    /** The players in finishing order, each with the compliment for their place. */
    static List<Place> places(List<GameSnapshot.PlayerView> players, List<Integer> ranking) {
        List<Place> result = new ArrayList<>();
        for (int id : ranking)
            for (GameSnapshot.PlayerView p : players)
                if (p.id() == id) {
                    int place = result.size() + 1;
                    result.add(new Place(place, p.name(), p.color(), COMPLIMENTS[Math.min(place, COMPLIMENTS.length) - 1]));
                }
        return result;
    }

    /** The big line at the top of the window. */
    static String headline(List<Place> places) {
        return places.isEmpty() ? "Match complete!" : places.get(0).name() + " wins the match!";
    }

    /** "Match time 07:05" (hours only when needed). */
    static String matchTime(long seconds) {
        long h = seconds / 3600, m = seconds % 3600 / 60, s = seconds % 60;
        return "Match time " + (h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%02d:%02d", m, s));
    }

    // ------------------------------------------------------------------ the panel

    private final List<Place> places;
    private final float[][] confetti;       // x, y, speed, drift, size, colour index, spin
    private final Timer fall;
    private int frames;

    MatchCelebration(GameSnapshot snapshot) {
        places = places(snapshot.players(), snapshot.ranking());
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        JPanel podium = new Podium();
        podium.setAlignmentX(LEFT_ALIGNMENT);
        add(podium);
        add(Box.createVerticalStrut(10));

        for (Place p : places) {
            JLabel line = new JLabel(medal(p.place()) + "   " + Bidi.isolate(p.name()) + "  –  " + p.compliment());
            line.setFont(Fonts.forText(p.name(), p.place() == 1 ? Fonts.Weight.SEMIBOLD : Fonts.Weight.REGULAR, p.place() == 1 ? 15.5f : 14f));
            line.setForeground(p.place() == 1 ? Theme.TEXT : Theme.MUTED);
            line.setName("celebrationPlace" + p.place());
            line.setBorder(BorderFactory.createEmptyBorder(3, 4, 3, 0));
            line.setAlignmentX(LEFT_ALIGNMENT);
            add(line);
        }
        add(Box.createVerticalStrut(8));
        JLabel time = Theme.label(matchTime(snapshot.elapsedSeconds()), 12.5f, Fonts.Weight.MEDIUM, Theme.FAINT);
        time.setName("celebrationTime");
        time.setAlignmentX(LEFT_ALIGNMENT);
        add(time);

        Random r = new Random(11);
        confetti = new float[90][];
        for (int i = 0; i < confetti.length; i++)
            confetti[i] = new float[]{r.nextFloat(), -r.nextFloat() * 1.2f, 0.006f + r.nextFloat() * 0.01f,
                (r.nextFloat() - 0.5f) * 0.004f, 4 + r.nextFloat() * 5, r.nextInt(6), r.nextFloat() * 6.28f};
        fall = new Timer(30, e -> {
            frames++;
            for (float[] c : confetti) { c[1] += c[2]; c[0] += c[3]; c[6] += 0.15f; }
            repaint();
            if (frames > 140) ((Timer) e.getSource()).stop();    // about four seconds
        });
    }

    @Override public void addNotify() { super.addNotify(); frames = 0; fall.start(); }
    @Override public void removeNotify() { fall.stop(); super.removeNotify(); }

    static String medal(int place) {
        return switch (place) { case 1 -> "1st"; case 2 -> "2nd"; case 3 -> "3rd"; default -> place + "th"; };
    }

    /** Confetti is drawn over everything while it falls. */
    @Override public void paint(Graphics graphics) {
        super.paint(graphics);
        if (!fall.isRunning()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color[] colours = {GOLD, SILVER, Theme.piece(PlayerColor.GREEN), Theme.piece(PlayerColor.YELLOW),
            Theme.piece(PlayerColor.BLUE), Theme.piece(PlayerColor.RED)};
        float fade = Math.min(1f, (140 - frames) / 30f);
        for (float[] c : confetti) {
            if (c[1] < 0 || c[1] > 1) continue;
            Color k = colours[(int) c[5]];
            g.setColor(new Color(k.getRed(), k.getGreen(), k.getBlue(), Math.round(220 * Math.max(0, fade))));
            Graphics2D piece = (Graphics2D) g.create();
            piece.translate(c[0] * getWidth(), c[1] * getHeight());
            piece.rotate(c[6]);
            piece.fill(new Rectangle2DFloat(-c[4] / 2, -c[4] / 4, c[4], c[4] / 2));
            piece.dispose();
        }
        g.dispose();
    }

    private static final class Rectangle2DFloat extends java.awt.geom.Rectangle2D.Float {
        private static final long serialVersionUID = 1L;
        Rectangle2DFloat(float x, float y, float w, float h) { super(x, y, w, h); }
    }

    /** Blocks for 2nd, 1st and 3rd place (1st is the tallest, in the middle), each with the player's piece. */
    private final class Podium extends JPanel {
        private static final long serialVersionUID = 1L;
        Podium() {
            setOpaque(false);
            setPreferredSize(new Dimension(520, 210));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 210));
            getAccessibleContext().setAccessibleName(headline(places));
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight(), block = Math.min(150, (w - 40) / 3);
            int left = (w - 3 * block - 20) / 2;
            int[] order = {2, 1, 3};                 // left, middle, right
            int[] heights = {70, 100, 50};
            Color[] metals = {SILVER, GOLD, BRONZE};
            for (int k = 0; k < 3; k++) {
                int place = order[k];
                if (place > places.size()) continue;
                Place p = places.get(place - 1);
                int x = left + k * (block + 10), bh = heights[k], y = h - bh;
                Color m = metals[k];
                g.setPaint(new GradientPaint(0, y, m, 0, h, m.darker()));
                g.fill(new RoundRectangle2D.Float(x, y, block, bh, 10, 10));
                g.setColor(new Color(0, 0, 0, 60));
                g.setFont(Fonts.ui(Fonts.Weight.BOLD, place == 1 ? 34f : 26f));
                FontMetrics fm = g.getFontMetrics();
                String n = String.valueOf(place);
                g.drawString(n, x + (block - fm.stringWidth(n)) / 2f, y + bh / 2f + fm.getAscent() / 2.6f);

                double r = place == 1 ? 22 : 17, cx = x + block / 2.0, cy = y - r - 26;
                Shape jewel = SoldierPiece.jewel(p.color(), cx, cy, r);
                g.setColor(Theme.piece(p.color())); g.fill(jewel);
                g.setColor(Color.WHITE); g.setStroke(new BasicStroke(1.6f)); g.draw(jewel);
                if (place == 1) {                    // a small crown over the winner
                    g.setColor(GOLD);
                    int bx = (int) cx, by = (int) (cy - r - 8);
                    g.fillPolygon(new int[]{bx - 14, bx - 14, bx - 7, bx, bx + 7, bx + 14, bx + 14},
                                  new int[]{by + 8, by - 6, by + 1, by - 10, by + 1, by - 6, by + 8}, 7);
                }
                String name = Bidi.isolate(p.name());
                g.setFont(Fonts.forText(p.name(), Fonts.Weight.SEMIBOLD, place == 1 ? 15f : 13f));
                fm = g.getFontMetrics();
                g.setColor(place == 1 ? Theme.TEXT : Theme.MUTED);
                g.drawString(name, (float) (cx - fm.stringWidth(name) / 2.0), y - 8);
            }
            g.dispose();
        }
    }
}
