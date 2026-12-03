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
    private final JPanel content = Theme.feltPanel(cards);
    private final SetupPanel setup;
    private final GamePanel game;
    private final HistoryPanel history;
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
        game.setOpaque(false);   // the felt table shows through every screen
        history = new HistoryPanel(actions);
        content.add(home(actions), "home"); content.add(setup, "setup"); content.add(game, "game"); content.add(history, "history");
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
        JPanel panel = new JPanel(new GridBagLayout()); panel.setOpaque(false);
        JPanel row = new JPanel(new GridBagLayout()); row.setOpaque(false);

        JPanel text = Theme.column();
        text.add(brand(14f, 22));
        text.add(Box.createVerticalStrut(20));
        JLabel title = new JLabel("<html>Roll, race home,<br>and answer for it.</html>");
        title.setFont(Fonts.ui(Fonts.Weight.BOLD, 44f)); title.setForeground(Theme.TEXT);
        text.add(title);
        text.add(Box.createVerticalStrut(14));
        JLabel intro = new JLabel("<html><div style='width:360px'>Classic Ludo for two to four players around one table, with software engineering questions on the board.</div></html>");
        intro.setFont(Fonts.ui(Fonts.Weight.REGULAR, 16f)); intro.setForeground(Theme.MUTED);
        text.add(intro);
        text.add(Box.createVerticalStrut(30));

        JButton start = menuButton("newGame", "New game", Theme.Kind.PRIMARY, "→");
        start.setMnemonic('N');
        start.addActionListener(e -> actions.newGame());
        JButton history = menuButton("history", "Game history", Theme.Kind.SECONDARY, "→");
        history.setMnemonic('H');
        history.addActionListener(e -> actions.history());
        JButton questions = menuButton("questionManagement", "Question management", Theme.Kind.SECONDARY, "Soon");
        questions.setEnabled(false); questions.setToolTipText("Question management is not available yet.");
        for (JButton b : new JButton[]{start, history, questions}) { text.add(b); text.add(Box.createVerticalStrut(10)); }
        text.add(Box.createVerticalStrut(14));
        text.add(Theme.label("Software Engineering and QA  ·  University of Haifa  ·  Team Rhino", 12.5f, Fonts.Weight.REGULAR, Theme.FAINT));

        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST; c.insets = new Insets(0, 0, 0, 40);
        row.add(text, c);
        c.gridx = 1; c.insets = new Insets(0, 0, 0, 0);
        row.add(new BoardArt(), c);
        panel.add(row);
        return panel;
    }

    /** Wordmark: a brass diamond and RHINO LUDO in spaced brass capitals. */
    static JComponent brand(float size, int tile) {
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); brand.setOpaque(false);
        brand.add(new JComponent() {
            private static final long serialVersionUID = 1L;
            { setPreferredSize(new Dimension(tile, tile)); }
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                float c = tile / 2f, r = tile / 2f - 1;
                Path2D d = new Path2D.Float(); d.moveTo(c, c - r); d.lineTo(c + r, c); d.lineTo(c, c + r); d.lineTo(c - r, c); d.closePath();
                g.setPaint(new GradientPaint(0, 0, Theme.BRASS_TOP, 0, tile, Theme.BRASS));
                g.fill(d);
                Model.PlayerColor[] order = {Model.PlayerColor.GREEN, Model.PlayerColor.YELLOW, Model.PlayerColor.BLUE, Model.PlayerColor.RED};
                float q = r * 0.32f, o = r * 0.36f;
                float[][] at = {{0, -o}, {o, 0}, {0, o}, {-o, 0}};
                for (int i = 0; i < 4; i++) {   // four jewels, one per player colour
                    g.setColor(Theme.piece(order[i]));
                    g.fill(new java.awt.geom.Ellipse2D.Float(c + at[i][0] - q / 2, c + at[i][1] - q / 2, q, q));
                }
                g.dispose();
            }
        });
        JLabel word = new JLabel("R H I N O   L U D O");
        word.setFont(Fonts.ui(Fonts.Weight.BOLD, size)); word.setForeground(Theme.BRASS_LIGHT);
        word.getAccessibleContext().setAccessibleName("Rhino Ludo");
        brand.add(word);
        brand.setMaximumSize(brand.getPreferredSize());
        return brand;
    }

    private static JButton menuButton(String name, String text, Theme.Kind kind, String trailing) {
        JButton b = Theme.button(name, text, kind);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setFont(Fonts.ui(kind == Theme.Kind.PRIMARY ? Fonts.Weight.BOLD : Fonts.Weight.MEDIUM, 17f));
        b.setLayout(new BorderLayout());
        JLabel tail = Theme.label(trailing, trailing.length() > 1 ? 13f : 18f, Fonts.Weight.MEDIUM, kind == Theme.Kind.PRIMARY ? Theme.ON_BRASS : Theme.FAINT);
        tail.setBorder(new EmptyBorder(0, 0, 0, 20));
        b.add(tail, BorderLayout.EAST);
        Dimension d = new Dimension(360, 54);
        b.setPreferredSize(d); b.setMaximumSize(d); b.setMinimumSize(d);
        return b;
    }

    /** Decorative board on the home screen: the felt table board, tilted, with all four armies. No game data. */
    static final class BoardArt extends JComponent {
        private static final long serialVersionUID = 1L;
        BoardArt() { setPreferredSize(new Dimension(480, 420)); setMinimumSize(new Dimension(260, 240)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            TableArt.paintTilted(g, getWidth(), getHeight() * 1.08f, Model.Difficulty.EASY, 1, color -> color.ordinal() + 1);
            g.dispose();
        }
    }

    public void showHome() { timer.stop(); cards.show(content, "home"); }
    /** The history screen with the given games (newest first), the file they are kept in and any problem. */
    public void showHistory(java.util.List<Model.GameRecord> games, String file, String problem) {
        timer.stop(); history.show(games, file, problem); cards.show(content, "history");
    }
    HistoryPanel historyPanel() { return history; }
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
        return choose("Start a new game", "Leave this game?", text("Set up a new game? The current game will be lost.", Theme.MUTED),
            new String[]{"Keep playing", "Leave game"}, 1) == 1;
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

    JPanel dialogContent = Theme.feltPanel(
        new BorderLayout(10, 10)
    );

    dialogContent.setBorder(
        new EmptyBorder(15, 15, 15, 15)
    );

    JButton continueButton = Theme.button(
        "continueQuestion", "Continue", Theme.Kind.PRIMARY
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

    JPanel ranking = Theme.column();
    ranking.add(Theme.label("FINAL RANKING", 11.5f, Fonts.Weight.SEMIBOLD, Theme.BRASS_LIGHT));
    ranking.add(Box.createVerticalStrut(8));
    int place = 1;
    for (int playerId : snapshot.ranking()) {
        for (GameSnapshot.PlayerView player : snapshot.players()) {
            if (player.id() != playerId) continue;
            JLabel line = Theme.label(place + ".  " + Bidi.isolate(player.name()), place == 1 ? 18f : 15f,
                place == 1 ? Fonts.Weight.BOLD : Fonts.Weight.MEDIUM, place == 1 ? Theme.TEXT : Theme.MUTED);
            line.setIcon(new ColourDot(Theme.piece(player.color())));
            line.setIconTextGap(10);
            line.setBorder(new EmptyBorder(3, 0, 3, 0));
            ranking.add(line);
            place++;
        }
    }
    int choice = choose("Match Complete", "Match complete!", ranking, new String[]{"View board", "New game"}, 1) == 1 ? 0 : 1;

    if (choice == 0) {
        actions.newGame();
    }
}

    private static JLabel text(String text, Color color) {
        JLabel l = new JLabel("<html><div style='width:300px'>" + text + "</div></html>");
        l.setFont(Fonts.ui(Fonts.Weight.REGULAR, 15f)); l.setForeground(color);
        return l;
    }

    /**
     * A small modal dialog on the felt table: heading, body and buttons (the last one or {@code primary}
     * is brass). Returns the chosen button's index, or -1 when the window is closed or Esc is pressed.
     */
    int choose(String title, String heading, JComponent body, String[] options, int primary) {
        JDialog dialog = new JDialog(this, title, true);
        dialog.setName("dialog_" + title.replace(' ', '_'));
        JPanel root = Theme.feltPanel(new BorderLayout(0, 18));
        root.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BRASS, 1), new EmptyBorder(24, 28, 22, 28)));
        JPanel top = Theme.column();
        top.add(Theme.label(heading, 22f, Fonts.Weight.BOLD, Theme.TEXT));
        top.add(Box.createVerticalStrut(12));
        top.add(body);
        root.add(top, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)); buttons.setOpaque(false);
        int[] result = {-1};
        for (int i = 0; i < options.length; i++) {
            int index = i;
            JButton b = Theme.button("dialogOption" + i, options[i], i == primary ? Theme.Kind.PRIMARY : Theme.Kind.GHOST);
            b.setPreferredSize(new Dimension(Math.max(130, b.getPreferredSize().width + 8), 44));
            b.addActionListener(e -> { result[0] = index; dialog.dispose(); });
            buttons.add(b);
            if (i == primary) dialog.getRootPane().setDefaultButton(b);
        }
        root.add(buttons, BorderLayout.SOUTH);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setContentPane(root);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(420, dialog.getHeight()));
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
        return result[0];
    }

    /** A player colour dot used as a label icon. */
    private record ColourDot(Color color) implements Icon {
        @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(color); g.fillOval(x, y, 12, 12);
            g.setColor(new Color(255, 255, 255, 120)); g.drawOval(x, y, 12, 12);
            g.dispose();
        }
        @Override public int getIconWidth() { return 13; }
        @Override public int getIconHeight() { return 13; }
    }
}
