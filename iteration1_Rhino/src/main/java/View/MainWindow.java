package View;

import Model.GameSnapshot;
import Model.Question;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

public final class MainWindow extends JFrame {
    private static final long serialVersionUID = 1L;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final SetupPanel setup;
    private final GamePanel game;
    private final GameActions actions;
private boolean endDialogShown = false;
    private final QuestionPanel questionPanel = new QuestionPanel();
private JDialog questionDialog;
private String activeQuestionId;
    private final Timer timer;

    public MainWindow(GameActions actions) {
        super("Rhino Ludo"); setName("rhinoWindow");
        this.actions = actions;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        content.setBackground(Theme.TABLE);
        setContentPane(content);
        setup = new SetupPanel(actions); game = new GamePanel(actions);
        content.add(home(actions), "home"); content.add(setup, "setup"); content.add(game, "game");
        timer = new Timer(1000, e -> actions.refreshClock());
        Rectangle usable = usableArea(getGraphicsConfiguration());
        Rectangle place = placement(usable, PREFERRED_SIZE, MINIMUM_SIZE);
        setMinimumSize(new Dimension(Math.min(MINIMUM_SIZE.width, usable.width), Math.min(MINIMUM_SIZE.height, usable.height)));
        setBounds(place);
        addWindowListener(new java.awt.event.WindowAdapter() { @Override public void windowClosed(java.awt.event.WindowEvent e) { timer.stop(); } });
    }

    static final Dimension PREFERRED_SIZE = new Dimension(1200, 820), MINIMUM_SIZE = new Dimension(900, 640);
    static final int SCREEN_MARGIN = 16;

    /**
     * The part of the window's screen that windows may use: the screen bounds minus the taskbar
     * or docks (screen insets), wherever they are. Works per monitor and with display scaling,
     * because Java reports both in the same logical units.
     */
    static Rectangle usableArea(GraphicsConfiguration gc) {
        if (gc == null) return GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Rectangle b = gc.getBounds();
        Insets i = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        return new Rectangle(b.x + i.left, b.y + i.top, Math.max(1, b.width - i.left - i.right), Math.max(1, b.height - i.top - i.bottom));
    }

    /**
     * Window bounds: the preferred size, reduced to fit the usable area with a small margin, never
     * below the minimum size unless the usable area itself is smaller; centred in the usable area.
     * The result always lies completely inside the usable area.
     */
    static Rectangle placement(Rectangle usable, Dimension preferred, Dimension minimum) {
        int roomW = Math.max(1, usable.width - 2 * SCREEN_MARGIN), roomH = Math.max(1, usable.height - 2 * SCREEN_MARGIN);
        int w = Math.min(preferred.width, roomW), h = Math.min(preferred.height, roomH);
        w = Math.min(Math.max(w, minimum.width), usable.width);
        h = Math.min(Math.max(h, minimum.height), usable.height);
        return new Rectangle(usable.x + (usable.width - w) / 2, usable.y + (usable.height - h) / 2, w, h);
    }

    private JPanel home(GameActions actions) {
        JPanel panel = new JPanel(new GridBagLayout()); panel.setBackground(Theme.TABLE);
        JPanel row = new JPanel(new GridBagLayout()); row.setOpaque(false);

        JPanel text = Theme.column();
        text.add(brand(15f, 26));
        text.add(Box.createVerticalStrut(18));
        JLabel title = new JLabel("<html>Roll, race home,<br>and answer for it.</html>");
        title.setFont(Fonts.ui(Fonts.Weight.BOLD, 44f)); title.setForeground(Theme.TEXT);
        text.add(title);
        text.add(Box.createVerticalStrut(14));
        JLabel intro = new JLabel("<html><div style='width:360px'>Classic Ludo for two to four players on one screen, with software engineering questions on the board.</div></html>");
        intro.setFont(Fonts.ui(Fonts.Weight.REGULAR, 16f)); intro.setForeground(Theme.MUTED);
        text.add(intro);
        text.add(Box.createVerticalStrut(30));

        JButton start = menuButton("newGame", "New game", Theme.Kind.PRIMARY, "→");
        start.addActionListener(e -> actions.newGame());
        JButton history = menuButton("history", "Game history", Theme.Kind.SECONDARY, "Soon");
        history.setEnabled(false); history.setToolTipText("Game history is not available yet.");
        JButton questions = menuButton("questionManagement", "Question management", Theme.Kind.SECONDARY, "Soon");
        questions.setEnabled(false); questions.setToolTipText("Question management is not available yet.");
        for (JButton b : new JButton[]{start, history, questions}) { text.add(b); text.add(Box.createVerticalStrut(10)); }
        text.add(Box.createVerticalStrut(14));
        text.add(Theme.label("Software Engineering and QA · University of Haifa · Team Rhino", 12.5f, Fonts.Weight.REGULAR, Theme.FAINT));

        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST; c.insets = new Insets(0, 0, 0, 56);
        row.add(text, c);
        c.gridx = 1; c.insets = new Insets(0, 0, 0, 0);
        row.add(new BoardArt(), c);
        panel.add(row);
        return panel;
    }

    /** Wordmark: four coloured tiles and RHINO LUDO. */
    static JComponent brand(float size, int tile) {
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); brand.setOpaque(false);
        brand.add(new JComponent() {
            private static final long serialVersionUID = 1L;
            { setPreferredSize(new Dimension(tile, tile)); getAccessibleContext(); }
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                float s = (tile - 3) / 2f, r = Math.max(3, tile / 7f);
                Model.PlayerColor[] order = {Model.PlayerColor.GREEN, Model.PlayerColor.YELLOW, Model.PlayerColor.RED, Model.PlayerColor.BLUE};
                for (int i = 0; i < 4; i++) {
                    g.setColor(Theme.piece(order[i]));
                    g.fill(new RoundRectangle2D.Float((i % 2) * (s + 3), (i / 2) * (s + 3), s, s, r, r));
                }
                g.dispose();
            }
        });
        JLabel word = new JLabel("RHINO LUDO");
        word.setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, size)); word.setForeground(Theme.TEXT);
        brand.add(word);
        brand.setMaximumSize(brand.getPreferredSize());
        return brand;
    }

    private static JButton menuButton(String name, String text, Theme.Kind kind, String trailing) {
        JButton b = Theme.button(name, text, kind);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setFont(Fonts.ui(kind == Theme.Kind.PRIMARY ? Fonts.Weight.SEMIBOLD : Fonts.Weight.MEDIUM, 17f));
        b.setLayout(new BorderLayout());
        JLabel tail = Theme.label(trailing, trailing.length() > 1 ? 13f : 18f, Fonts.Weight.MEDIUM, kind == Theme.Kind.PRIMARY ? Theme.TABLE : Theme.FAINT);
        tail.setBorder(new EmptyBorder(0, 0, 0, 20));
        b.add(tail, BorderLayout.EAST);
        Dimension d = new Dimension(360, 54);
        b.setPreferredSize(d); b.setMaximumSize(d); b.setMinimumSize(d);
        return b;
    }

    /** Decorative empty board on the home screen; draws no game data. */
    static final class BoardArt extends JComponent {
        private static final long serialVersionUID = 1L;
        BoardArt() { setPreferredSize(new Dimension(440, 440)); setMinimumSize(new Dimension(240, 240)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int size = Math.min(getWidth(), getHeight()) - 24;
            int ox = (getWidth() - size) / 2, oy = (getHeight() - size) / 2;
            for (int i = 6; i >= 1; i--) { g.setColor(new Color(0, 0, 0, 14)); g.fill(new RoundRectangle2D.Float(ox - i, oy + 8 - i + i, size + 2 * i, size + 2 * i, 28, 28)); }
            g.setColor(Theme.PAPER); g.fill(new RoundRectangle2D.Float(ox, oy, size, size, 22, 22));
            float pad = 8, u = (size - 2 * pad) / 15f, bx = ox + pad, by = oy + pad;
            Model.PlayerColor[] corner = {Model.PlayerColor.GREEN, Model.PlayerColor.YELLOW, Model.PlayerColor.RED, Model.PlayerColor.BLUE};
            int[][] at = {{0, 0}, {9, 0}, {0, 9}, {9, 9}};
            g.setStroke(new BasicStroke(1f));
            for (int col = 0; col < 15; col++) for (int r = 0; r < 15; r++) {
                boolean arm = (col >= 6 && col <= 8) != (r >= 6 && r <= 8);
                if (!arm) continue;
                g.setColor(Theme.BOARD_LINE); g.draw(new Rectangle.Float(bx + col * u, by + r * u, u, u));
            }
            for (int i = 0; i < 4; i++) {
                float x = bx + at[i][0] * u, y = by + at[i][1] * u;
                g.setColor(Theme.piece(corner[i])); g.fill(new RoundRectangle2D.Float(x + 2, y + 2, 6 * u - 4, 6 * u - 4, 16, 16));
                g.setColor(Theme.PAPER); g.fill(new RoundRectangle2D.Float(x + 1.0f * u, y + 1.0f * u, 4 * u, 4 * u, 12, 12));
                for (int k = 0; k < 4; k++) {
                    float cx = x + (2.0f + (k % 2) * 2) * u, cy = y + (2.0f + (k / 2) * 2) * u, rr = u * 0.42f;
                    g.setColor(Theme.piece(corner[i])); g.fill(new java.awt.geom.Ellipse2D.Float(cx - rr, cy - rr, 2 * rr, 2 * rr));
                    g.setColor(Color.WHITE); g.setStroke(new BasicStroke(Math.max(1.5f, u * 0.1f))); g.draw(new java.awt.geom.Ellipse2D.Float(cx - rr, cy - rr, 2 * rr, 2 * rr));
                }
            }
            float cx = bx + 7.5f * u, cy = by + 7.5f * u, l = bx + 6 * u, t = by + 6 * u, rr = bx + 9 * u, bb = by + 9 * u;
            float[][] tri = {{l, t, l, bb}, {l, t, rr, t}, {rr, t, rr, bb}, {l, bb, rr, bb}};
            Model.PlayerColor[] side = {Model.PlayerColor.GREEN, Model.PlayerColor.YELLOW, Model.PlayerColor.BLUE, Model.PlayerColor.RED};
            for (int i = 0; i < 4; i++) {
                Path2D p = new Path2D.Float(); p.moveTo(tri[i][0], tri[i][1]); p.lineTo(tri[i][2], tri[i][3]); p.lineTo(cx, cy); p.closePath();
                g.setColor(Theme.piece(side[i])); g.fill(p);
            }
            g.dispose();
        }
    }

    public void showHome() { timer.stop(); cards.show(content, "home"); }
    public void showSetup() { timer.stop(); setup.clearError(); cards.show(content, "setup"); }
    public void showSetupError(String message) { setup.showError(message); }
public void showGame(GameSnapshot snapshot) {
    endDialogShown = false;
    clearQuestion();
    game.display(snapshot);
    cards.show(content, "game");
    timer.start();
} 
public void display(GameSnapshot snapshot) {

    game.display(snapshot);

    if (snapshot.finished() && !endDialogShown) {

        endDialogShown = true;

        timer.stop();

        showMatchComplete(snapshot);
    }
}
    public void updateClock(long seconds) { game.updateClock(seconds); }
    public boolean confirmNewGame() {
        return JOptionPane.showConfirmDialog(this, "Leave this game and set up a new one? The current game will be lost.",
            "Start a new game", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }
    public void showQuestion(Question question, GameActions actions) {

    if (question.id().equals(activeQuestionId)) {
        return;
    }

    clearQuestion();
    activeQuestionId = question.id();

    questionDialog = new JDialog(
        this,
        "Educational Question",
        true
    );

    questionDialog.setDefaultCloseOperation(
        WindowConstants.DO_NOTHING_ON_CLOSE
    );

    JPanel dialogContent = new JPanel(
        new BorderLayout(10, 10)
    );

    dialogContent.setBorder(
        new EmptyBorder(15, 15, 15, 15)
    );

    JButton continueButton = Theme.button(
        "continueQuestion", "Continue"
    );

    continueButton.setEnabled(false);

    JDialog dialog = questionDialog;

    continueButton.addActionListener(e -> {
        dialog.dispose();
    });

    questionPanel.showQuestion(
        question.prompt(),
        question.options(),
        answerIndex -> {

            continueButton.setEnabled(true);

            actions.answerQuestion(
                question.id(),
                answerIndex
            );
        }
    );

    dialogContent.add(
        questionPanel,
        BorderLayout.CENTER
    );

    dialogContent.add(
        continueButton,
        BorderLayout.SOUTH
    );

    questionDialog.setContentPane(dialogContent);
    questionDialog.pack();
    questionDialog.setSize(
        Math.max(500, questionDialog.getWidth()),
        Math.max(380, questionDialog.getHeight())
    );

    questionDialog.setLocationRelativeTo(this);
    questionDialog.setVisible(true);
}

public void clearQuestion() {

    if (questionDialog != null) {
        questionDialog.dispose();
        questionDialog = null;
    }

    activeQuestionId = null;
    questionPanel.clearQuestion();
}
private void showMatchComplete(GameSnapshot snapshot) {

    StringBuilder results = new StringBuilder();

    results.append("Match Complete!\n\n");
    results.append("FINAL RANKING\n\n");

    int position = 1;

    for (int playerId : snapshot.ranking()) {

        for (GameSnapshot.PlayerView player
                : snapshot.players()) {

            if (player.id() == playerId) {

                results.append(position)
                       .append(". ")
                       .append(player.name())
                       .append("\n");

                position++;
                break;
            }
        }
    }

    Object[] options = {
        "New game",
        "View board"
    };

    int choice = JOptionPane.showOptionDialog(
        this,
        results.toString(),
        "Match Complete",
        JOptionPane.DEFAULT_OPTION,
        JOptionPane.INFORMATION_MESSAGE,
        null,
        options,
        options[0]
    );

    if (choice == 0) {
        actions.newGame();
    }
}
}
