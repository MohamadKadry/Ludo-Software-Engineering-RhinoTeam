package View;

import Model.Difficulty;
import Model.PlayerColor;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * "How to play": a step-by-step tutorial for each level. Easy teaches the base rules; Medium and Hard
 * teach only what each of them adds (rings, Boost dice, question and surprise squares, timers).
 * Back / Next move through the steps; the last step offers to start a game.
 */
public final class TutorialPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    /** The picture next to a step. */
    enum Art { PIECES, SIX, MOVE, CAPTURE, SAFE, BLOCK, FINISH, RINGS, BOOST, ULTRA, QUESTION, TIMER, SURPRISE, HELP }

    record Step(String title, String body, Art art) { }

    /** The tutorial for each level; the facts come from the game rules in Model. */
    static List<Step> steps(Difficulty level) {
        return switch (level) {
            case EASY -> List.of(
                new Step("The goal", "Each player has 4 pieces waiting in a castle. Bring all 4 around the board and into "
                    + "your home path. The first player to finish all pieces wins; the others are ranked by the order they finish.", Art.PIECES),
                new Step("Leaving the castle", "Press Roll die. A piece can leave the castle only when the die shows 6: it moves "
                    + "to your start square. Every 6 also gives you another roll, but a third 6 in a row is cancelled and the turn ends.", Art.SIX),
                new Step("Moving a piece", "After a roll, the pieces that can move get a ring. Click one on the board, or press its "
                    + "number button (1 to 4) in the side panel. The piece walks as many squares as the die shows.", Art.MOVE),
                new Step("Capturing", "Land on a square with a single opponent piece and it goes back to its castle. Start squares, "
                    + "protected squares and the home path are safe: nobody can be captured there.", Art.CAPTURE),
                new Step("Double Block", "Two pieces of the same player on one square make a Double Block. Opponents cannot pass it; "
                    + "a piece that would pass it stops in front of it.", Art.BLOCK),
                new Step("Coming home", "At the arrow in your colour a piece turns into your home path. It must reach the finish with "
                    + "an exact roll: a roll that would go past the finish cannot be used for that piece.", Art.FINISH),
                new Step("Need help?", "If nothing happens for 10 seconds, the next thing to press starts to blink. Pause stops the "
                    + "game clock whenever you need a break. Ready to try the Classic Table?", Art.HELP));
            case MEDIUM -> List.of(
                new Step("The Strategist's Board", "Medium plays like Easy, on a bigger board: two rings and 116 squares. "
                    + "It adds the Boost die, question squares and surprise squares.", Art.RINGS),
                new Step("The Boost die", "You roll the step die and the Boost die (1 to 3) together. On the shared route a piece moves "
                    + "step × (Boost − 1): ×0, ×1 or ×2. A Boost 1 means ×0, so pieces on the route stay put. Leaving the castle and "
                    + "the home path use the step die only.", Art.BOOST),
                new Step("Question squares", "Land on a question square and a question opens. Each square has its own level: "
                    + "a right answer moves the piece 1, 2 or 3 squares forward (Easy, Medium, Hard question), a wrong one as many back.", Art.QUESTION),
                new Step("Answering in time", "Click an answer, then press Confirm answer: until you confirm you can still change it. "
                    + "Medium allows 60 seconds by default. Uncheck Timer in setup for unlimited time. A timeout counts as a wrong answer.", Art.TIMER),
                new Step("Surprise squares", "A surprise square draws one of six surprises: straight to the finish (10%), send an "
                    + "opponent's piece back (10%), back to the castle (10%), 3 squares back (30%), lose the next turn (30%) "
                    + "or an extra turn with the UltraBoost dice (10%).", Art.SURPRISE),
                new Step("Ready?", "Pause also stops the question timer and hides the question, so a break cannot be used to think "
                    + "longer. Ready to try the Strategist's Board?", Art.HELP));
            case HARD -> List.of(
                new Step("The Gauntlet", "Hard is the biggest board: three rings and 188 squares, with more question squares "
                    + "and more surprise squares than Medium.", Art.RINGS),
                new Step("The UltraBoost die", "Hard rolls the step die with the UltraBoost die (1 to 6). On the shared route a piece "
                    + "moves step × (UltraBoost − 1), from ×0 up to ×5: a 6 and a 6 move 30 squares! Leaving the castle and the home "
                    + "path still use the step die only.", Art.ULTRA),
                new Step("Questions under pressure", "Questions work as on Medium, with an optional timer of 30 seconds. Pick an answer, "
                    + "press Confirm answer, and watch the timer: in the last 10 seconds it turns red.", Art.TIMER),
                new Step("Surprises", "Surprise squares draw the same six surprises as on Medium. The rarest good one is an extra "
                    + "turn with the UltraBoost dice, and the most common ones send you back or skip your next turn.", Art.SURPRISE),
                new Step("Ready?", "Long jumps make captures easy and blocks matter more. Ready to run the Gauntlet?", Art.HELP));
        };
    }

    private Difficulty level = Difficulty.EASY;
    private int index;
    private final JButton[] tabs = new JButton[3];
    private final JLabel counter = Theme.label(" ", 12.5f, Fonts.Weight.SEMIBOLD, Theme.SAND);
    private final JLabel title = Theme.label(" ", 26f, Fonts.Weight.BOLD, Theme.TEXT);
    private final JTextArea body = new Theme.MessageArea(5, 34, Fonts.Weight.REGULAR, 16f);
    private final Picture picture = new Picture();
    private final Dots dots = new Dots();
    private final JButton back = Theme.button("tutorialBack", "Back", Theme.Kind.GHOST);
    private final JButton next = Theme.button("tutorialNext", "Next", Theme.Kind.PRIMARY);
        @SuppressWarnings("unused")

    private final GameActions actions;

    public TutorialPanel(GameActions actions) {
        super(new BorderLayout());
        this.actions = actions;
        setOpaque(false);
        setName("tutorialPanel");

        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        header.setBorder(new EmptyBorder(14, 32, 6, 32));
        header.add(MainWindow.brand(12f, 18), BorderLayout.WEST);
        JLabel heading = Theme.label("HOW TO PLAY", 13f, Fonts.Weight.SEMIBOLD, Theme.SAND);
        heading.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(heading, BorderLayout.CENTER);
        JButton menu = Theme.button("tutorialMenu", "Main menu", Theme.Kind.GHOST);
        menu.setPreferredSize(new Dimension(160, 46));   // same size as Main menu on the History screen, so the text fits
        menu.addActionListener(e -> actions.mainMenu());
        header.add(ThemeSwitch.withToggle(menu), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Level tabs
        JPanel levels = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0)); levels.setOpaque(false);
        Difficulty[] all = Difficulty.values();
        for (int i = 0; i < all.length; i++) {
            Difficulty d = all[i];
            tabs[i] = Theme.button("tutorial" + d, d.toString(), Theme.Kind.SECONDARY);
            tabs[i].setPreferredSize(new Dimension(150, 42));
            tabs[i].addActionListener(e -> showLevel(d));
            levels.add(tabs[i]);
        }

        // The step card: picture on the left, text on the right
        Theme.Card card = Theme.card(new BorderLayout(28, 0));
        card.setBorder(new EmptyBorder(28, 30, 24, 30));
        picture.setPreferredSize(new Dimension(260, 230));
        card.add(picture, BorderLayout.WEST);
        JPanel text = Theme.column();
        counter.setName("tutorialCounter");
        title.setName("tutorialTitle");
        body.setName("tutorialBody");
        text.add(counter); text.add(Box.createVerticalStrut(8));
        text.add(title); text.add(Box.createVerticalStrut(12));
        text.add(body);
        card.add(text, BorderLayout.CENTER);
        JPanel nav = new JPanel(new BorderLayout()); nav.setOpaque(false);
        nav.setBorder(new EmptyBorder(18, 0, 0, 0));
        back.setPreferredSize(new Dimension(120, 44));
        next.setPreferredSize(new Dimension(190, 44));
        back.addActionListener(e -> go(-1));
        next.addActionListener(e -> {
            if (index < steps(level).size() - 1) go(1);
            else actions.newGame();   // last step: start a game
        });
        nav.add(back, BorderLayout.WEST);
        nav.add(dots, BorderLayout.CENTER);
        nav.add(next, BorderLayout.EAST);
        card.add(nav, BorderLayout.SOUTH);
        card.setPreferredSize(new Dimension(860, 420));

        JPanel middle = new JPanel(new GridBagLayout()); middle.setOpaque(false);
        JPanel stack = Theme.column();
        levels.setAlignmentX(0.5f); card.setAlignmentX(0.5f);
        stack.add(levels); stack.add(Box.createVerticalStrut(18)); stack.add(card);
        middle.add(stack);
        add(middle, BorderLayout.CENTER);
        showLevel(Difficulty.EASY);
    }

    /** Opens the tutorial at the first step of a level. */
    public void showLevel(Difficulty d) {
        level = d;
        index = 0;
        refresh();
    }

    Difficulty level() { return level; }
    int index() { return index; }

    private void go(int delta) {
        index = Math.max(0, Math.min(steps(level).size() - 1, index + delta));
        refresh();
    }

    private void refresh() {
        List<Step> list = steps(level);
        Step step = list.get(index);
        for (int i = 0; i < tabs.length; i++) {
            boolean on = Difficulty.values()[i] == level;
            tabs[i].putClientProperty("rhino.selected", on);
            tabs[i].getAccessibleContext().setAccessibleDescription(on ? "selected" : null);
            tabs[i].repaint();
        }
        counter.setText(level.toString().toUpperCase(java.util.Locale.ROOT) + "  ·  STEP " + (index + 1) + " OF " + list.size());
        title.setText(step.title());
        body.setText(step.body()); body.setCaretPosition(0);
        body.setForeground(Theme.MUTED);
        picture.art = step.art();
        picture.repaint();
        dots.count = list.size(); dots.at = index; dots.repaint();
        back.setEnabled(index > 0);
        next.setText(index == list.size() - 1 ? "Start a game" : "Next");
    }

    /** Step dots between Back and Next. */
    private static final class Dots extends JComponent {
        private static final long serialVersionUID = 1L;
        int count, at;
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int gap = 18, w = (count - 1) * gap, x0 = (getWidth() - w) / 2, y = getHeight() / 2;
            for (int i = 0; i < count; i++) {
                int r = i == at ? 6 : 4;
                g.setColor(i == at ? Theme.BRASS_LIGHT : Theme.LINE);
                g.fillOval(x0 + i * gap - r, y - r, 2 * r, 2 * r);
            }
            g.dispose();
        }
    }

    /** Draws the picture of a step with the game's own pieces and dice. */
    private static final class Picture extends JComponent {
        private static final long serialVersionUID = 1L;
        Art art = Art.PIECES;

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2;
            Shape plate = new RoundRectangle2D.Float(2, 2, w - 4, h - 4, 22, 22);
            g.setColor(new Color(0x1B5A40)); g.fill(plate);   // a piece of the green board, the same in both modes
            g.setColor(new Color(0x8A7440)); g.setStroke(new BasicStroke(2f)); g.draw(plate);
            switch (art) {
                case PIECES -> {
                    castle(g, cx - 70, cy - 70, 140, PlayerColor.GREEN);
                    for (int i = 0; i < 4; i++) piece(g, PlayerColor.GREEN, cx - 32 + (i % 2) * 64, cy - 28 + (i / 2) * 60, 16, i + 1);
                }
                case SIX -> { die(g, cx - 92, cy - 36, 72, 6, new Color(0xFAF8F3)); arrow(g, cx - 6, cy); piece(g, PlayerColor.YELLOW, cx + 60, cy, 22, 1); }
                case MOVE -> {
                    for (int i = 0; i < 5; i++) tile(g, 24 + i * 44, cy + 26, 40, i == 4 ? new Color(0xF2C451) : new Color(0xFAF8F3), null);
                    piece(g, PlayerColor.BLUE, 44, cy + 2, 16, 2);
                    ring(g, 44, cy + 2, 30);
                    die(g, cx - 30, 22, 60, 4, new Color(0xFAF8F3));
                }
                case CAPTURE -> {
                    tile(g, cx - 22, cy + 14, 44, new Color(0xFAF8F3), null);
                    piece(g, PlayerColor.RED, cx + 50, cy - 26, 15, 1);
                    piece(g, PlayerColor.GREEN, cx, cy, 20, 3);
                    caption(g, "back to its castle", cx + 50, cy - 60);
                }
                case SAFE -> tile(g, cx - 40, cy - 40, 80, new Color(0xFAF8F3), "★");
                case BLOCK -> {
                    tile(g, cx - 40, cy - 10, 80, new Color(0xFAF8F3), null);
                    piece(g, PlayerColor.YELLOW, cx - 16, cy, 16, 1);
                    piece(g, PlayerColor.YELLOW, cx + 16, cy, 16, 2);
                    caption(g, "nobody passes", cx, cy + 92);
                }
                case FINISH -> {
                    for (int i = 0; i < 4; i++) tile(g, cx - 92 + i * 46, cy + 10, 42, i == 3 ? new Color(0xF2C451) : new Color(0xFBEFC3), i == 3 ? "★" : null);
                    piece(g, PlayerColor.YELLOW, cx - 71, cy - 12, 15, 4);
                    caption(g, "exact roll to finish", cx, cy + 90);
                }
                case RINGS -> {
                    g.setStroke(new BasicStroke(10f));
                    for (int i = 0; i < 3; i++) {
                        g.setColor(i == 0 ? new Color(0xFAF8F3) : i == 1 ? new Color(0xE8DCBA) : new Color(0xC9B07A));
                        int s = 190 - i * 54;
                        g.draw(new RoundRectangle2D.Float(cx - s / 2f, cy - s / 2f, s, s, 18, 18));
                    }
                }
                case BOOST -> { die(g, cx - 96, cy - 34, 68, 4, new Color(0xFAF8F3)); times(g, cx, cy); die(g, cx + 28, cy - 34, 68, 3, new Color(0xF0D48C)); caption(g, "4 × (3 − 1) = 8 squares", cx, cy + 74); }
                case ULTRA -> { die(g, cx - 96, cy - 34, 68, 6, new Color(0xFAF8F3)); times(g, cx, cy); die(g, cx + 28, cy - 34, 68, 6, new Color(0xE2A04A)); caption(g, "6 × (6 − 1) = 30 squares", cx, cy + 74); }
                case QUESTION -> { tile(g, cx - 46, cy - 46, 92, new Color(0xF2C451), "?"); caption(g, "right: forward   ·   wrong: back", cx, cy + 82); }
                case TIMER -> clock(g, cx, cy - 6, 70);
                case SURPRISE -> { tile(g, cx - 46, cy - 46, 92, new Color(0xE9C2E8), "!"); caption(g, "one of six surprises", cx, cy + 82); }
                case HELP -> {
                    piece(g, PlayerColor.GREEN, cx - 60, cy, 18, 1); piece(g, PlayerColor.YELLOW, cx - 20, cy, 18, 1);
                    piece(g, PlayerColor.BLUE, cx + 20, cy, 18, 1); piece(g, PlayerColor.RED, cx + 60, cy, 18, 1);
                    caption(g, "good luck!", cx, cy + 78);
                }
            }
            g.dispose();
        }

        private static void piece(Graphics2D g, PlayerColor color, double cx, double cy, double r, int n) {
            SoldierPiece.paint(g, color, cx, cy, r, n);
        }

        private static void castle(Graphics2D g, int x, int y, int s, PlayerColor color) {
            g.setColor(Theme.piece(color)); g.fill(new RoundRectangle2D.Float(x, y, s, s, 22, 22));
            g.setColor(new Color(0xFAF8F3)); g.fill(new RoundRectangle2D.Float(x + 14, y + 14, s - 28, s - 28, 14, 14));
        }

        private static void tile(Graphics2D g, int x, int y, int s, Color fill, String symbol) {
            Shape t = new RoundRectangle2D.Float(x, y, s, s, 8, 8);
            g.setColor(fill); g.fill(t);
            g.setColor(new Color(0x2A2F3A)); g.setStroke(new BasicStroke(1.2f)); g.draw(t);
            if (symbol == null) return;
            g.setFont(Fonts.ui(Fonts.Weight.BOLD, s * 0.55f));
            FontMetrics m = g.getFontMetrics();
            g.drawString(symbol, x + (s - m.stringWidth(symbol)) / 2, y + (s + m.getAscent() - m.getDescent()) / 2);
        }

        private static void die(Graphics2D g, int x, int y, int s, int value, Color body) {
            Shape d = new RoundRectangle2D.Float(x, y, s, s, s / 4f, s / 4f);
            g.setColor(body); g.fill(d);
            g.setColor(new Color(0x2A2F3A)); g.setStroke(new BasicStroke(1.4f)); g.draw(d);
            int[][] spots = switch (value) {
                case 1 -> new int[][]{{1, 1}};
                case 2 -> new int[][]{{0, 0}, {2, 2}};
                case 3 -> new int[][]{{0, 0}, {1, 1}, {2, 2}};
                case 4 -> new int[][]{{0, 0}, {2, 0}, {0, 2}, {2, 2}};
                case 5 -> new int[][]{{0, 0}, {2, 0}, {1, 1}, {0, 2}, {2, 2}};
                default -> new int[][]{{0, 0}, {2, 0}, {0, 1}, {2, 1}, {0, 2}, {2, 2}};
            };
            float cell = s / 4f, r = s / 14f;
            for (int[] p : spots) g.fill(new java.awt.geom.Ellipse2D.Float(x + cell * (p[0] + 1) - r, y + cell * (p[1] + 1) - r, 2 * r, 2 * r));
        }

        private static void ring(Graphics2D g, double cx, double cy, double r) {
            g.setColor(new Color(0xFF, 0xF4, 0xC8, 170));
            g.setStroke(new BasicStroke(4f));
            g.draw(new java.awt.geom.Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        }

        private static void arrow(Graphics2D g, int cx, int cy) {
            g.setColor(new Color(0xF0D48C));
            g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(cx - 14, cy, cx + 14, cy); g.drawLine(cx + 4, cy - 10, cx + 14, cy); g.drawLine(cx + 4, cy + 10, cx + 14, cy);
        }

        private static void times(Graphics2D g, int cx, int cy) {
            g.setColor(new Color(0xF0D48C)); g.setFont(Fonts.ui(Fonts.Weight.BOLD, 30f));
            FontMetrics m = g.getFontMetrics(); g.drawString("×", cx - m.stringWidth("×") / 2, cy + m.getAscent() / 3);
        }

        private static void clock(Graphics2D g, int cx, int cy, int r) {
            g.setColor(new Color(0xFAF8F3)); g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
            g.setColor(new Color(0xB3261E)); g.setStroke(new BasicStroke(6f));
            g.drawArc(cx - r + 3, cy - r + 3, 2 * r - 6, 2 * r - 6, 90, -300);
            g.setColor(new Color(0x2A2F3A)); g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(cx, cy, cx, cy - r + 18); g.drawLine(cx, cy, cx + 22, cy + 10);
            g.setFont(Fonts.ui(Fonts.Weight.BOLD, 15f)); g.setColor(new Color(0xF6F0DC));
            String t = "60 s  ·  30 s"; FontMetrics m = g.getFontMetrics();
            g.drawString(t, cx - m.stringWidth(t) / 2, cy + r + 26);
        }

        private static void caption(Graphics2D g, String text, int cx, int y) {
            g.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13f)); g.setColor(new Color(0xF6F0DC));
            FontMetrics m = g.getFontMetrics(); g.drawString(text, cx - m.stringWidth(text) / 2, y);
        }
    }
}
