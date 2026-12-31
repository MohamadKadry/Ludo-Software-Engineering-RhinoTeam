package View;

import Model.GameSnapshot;
import Model.Question;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.Path2D;

public final class MainWindow extends JFrame {
    private static final long serialVersionUID = 1L;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = Theme.feltPanel(cards);
    private final SetupPanel setup;
    private final GamePanel game;
    private final HistoryPanel history;
    private final AdminPanel admin;
    private final TutorialPanel tutorial;
    private final CustomGamePanel custom;
    /** "Continue saved game" on the home screen, and the space under it; hidden when nothing is saved. */
    private JButton resume;
    private Component resumeGap;
    private JDialog adminLogin;
    private JLabel adminLoginError;
    private final GameActions actions;
private boolean endDialogShown = false;
    private final QuestionPanel questionPanel = new QuestionPanel();
private JDialog questionDialog;
/** Counts down the seconds left to answer (Medium and Hard); stopped once the answer is sent. */
private javax.swing.Timer questionTimer;
/** True when the open question ran out of time, so its result says so. */
private boolean timedOut;
/** Pauses or resumes the open question window (null when no question is open). */
private java.util.function.Consumer<Boolean> questionPause;
@SuppressWarnings("unused")

private String activeQuestionId;
/** True once the open question has been answered (its window then only waits for Continue). */
private boolean activeAnswered;
/** A question reached by the answer's own move: it opens when the player presses Continue. */
private Runnable nextQuestion;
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
        admin = new AdminPanel(actions);
        tutorial = new TutorialPanel(actions);
        // "Your own rules": opened from the Custom token on the setup screen, which then plays the chosen rules.
        custom = new CustomGamePanel(rules -> { setup.useCustom(rules); setup.clearError(); cards.show(content, "setup"); },
            () -> cards.show(content, "setup"), setup::seatOf);
        setup.onCustomize(this::showCustom);
        content.add(home(actions), "home"); content.add(setup, "setup"); content.add(game, "game"); content.add(history, "history"); content.add(admin, "admin"); content.add(tutorial, "tutorial"); content.add(custom, "custom");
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
        resume = menuButton("continueGame", "Continue saved game", Theme.Kind.SECONDARY, "→");
        resume.setMnemonic('C');
        resume.addActionListener(e -> actions.continueGame());
        resume.setVisible(false);   // shown by showHome when there is a saved game
        JButton howTo = menuButton("howToPlay", "How to play", Theme.Kind.SECONDARY, "→");
        howTo.setMnemonic('O');
        howTo.setToolTipText("A short tutorial for each level: Easy, Medium and Hard.");
        howTo.addActionListener(e -> actions.howToPlay());
        JButton history = menuButton("history", "Game history", Theme.Kind.SECONDARY, "→");
        history.setMnemonic('H');
        history.addActionListener(e -> actions.history());
        JButton questions = menuButton("questionManagement", "Question management", Theme.Kind.SECONDARY, "Admin");
        questions.setMnemonic('Q');
        questions.setToolTipText("For admins: add, edit and delete questions. Needs the admin password.");
        questions.addActionListener(e -> actions.questionManagement());
        for (JButton b : new JButton[]{start, resume, howTo, history, questions}) {
            text.add(b);
            Component gap = Box.createVerticalStrut(10);
            text.add(gap);
            if (b == resume) resumeGap = gap;
        }
        text.add(Box.createVerticalStrut(14));
        text.add(Theme.label("Software Engineering and QA  ·  University of Haifa  ·  Team Rhino", 12.5f, Fonts.Weight.REGULAR, Theme.FAINT));

        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST; c.insets = new Insets(0, 0, 0, 40);
        row.add(text, c);
        c.gridx = 1; c.insets = new Insets(0, 0, 0, 0);
        row.add(new BoardArt(), c);
        panel.add(row);
        // Light / dark mode switch in the top right corner of the home screen.
        JPanel corner = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0)); corner.setOpaque(false);
        corner.setBorder(new EmptyBorder(14, 32, 0, 32));
        corner.add(ThemeSwitch.button());
        JPanel screen = new JPanel(new BorderLayout()); screen.setOpaque(false);
        screen.add(panel, BorderLayout.CENTER);
        screen.add(corner, BorderLayout.NORTH);
        // Keyboard focus still starts on New game, not on the mode switch above it.
        screen.setFocusTraversalPolicyProvider(true);
        screen.setFocusTraversalPolicy(new LayoutFocusTraversalPolicy() {
            private static final long serialVersionUID = 1L;
            @Override public Component getDefaultComponent(Container root) { return start.isShowing() ? start : super.getDefaultComponent(root); }
        });
        return screen;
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

    public void showHome() { timer.stop(); refreshContinue(); cards.show(content, "home"); }

    /** Shows "Continue saved game" (with the players, level and time) only when a game is saved. */
    private void refreshContinue() {
        String summary = actions.savedGameSummary();
        boolean saved = summary != null;
        resume.setVisible(saved); resumeGap.setVisible(saved);
        resume.setToolTipText(saved ? summary : null);
        resume.getAccessibleContext().setAccessibleDescription(saved ? summary : null);
        if (saved && resume.getComponentCount() > 0 && resume.getComponent(0) instanceof JLabel tail)
            tail.setText(summary.substring(summary.indexOf("·") + 1, summary.lastIndexOf("·")).strip());   // the level
        resume.revalidate();
    }
    /** The "How to play" tutorial, opened at the first step of the Easy level. */
    public void showTutorial() { timer.stop(); tutorial.showLevel(Model.Difficulty.EASY); cards.show(content, "tutorial"); }
    TutorialPanel tutorialPanel() { return tutorial; }
    /** The history screen with the given games (newest first), the file they are kept in and any problem. */
    public void showHistory(java.util.List<Model.GameRecord> games, String file, String problem) {
        timer.stop(); history.show(games, file, problem); cards.show(content, "history");
    }
    HistoryPanel historyPanel() { return history; }
    public void showSetup() { timer.stop(); setup.clearError(); cards.show(content, "setup"); }
    /** "Your own rules" for a custom game, showing the rules chosen last time (or a starting point). */
    public void showCustom() { timer.stop(); custom.edit(setup.customRules()); cards.show(content, "custom"); }
    CustomGamePanel customPanel() { return custom; }
    GamePanel gamePanel() { return game; }
    SetupPanel setupPanel() { return setup; }
    public void showSetupError(String message) { setup.showError(message); }
/** The level name shown on the board screen: "Easy", "Medium", "Hard" or "Custom". */
public void showGameLabel(String label) { game.setLevelName(label); }
public void showGame(GameSnapshot snapshot) {
    endDialogShown = false;
    nextQuestion = null;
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

        // Open the window after every observer has heard the news, so the win sound plays with it
        // (a modal window opened here would hold the other observers, the sound included, until it closes).
        SwingUtilities.invokeLater(() -> showMatchComplete(snapshot));
    }
}
    public void updateClock(long seconds) { game.updateClock(seconds); }

    /** Shows the game as paused or running: the game screen, and the question window when one is open. */
    public void showPaused(boolean on) {
        game.setPaused(on);
        if (questionPause != null) questionPause.accept(on);
    }
    /** Runs {@code action} after the moving piece has reached its square. */
    public boolean gameShowing() { return game.isShowing(); }
    public void animateComputerRoll() { game.animateComputerRoll(); }
    /** Show the landing with both pieces present, wait for the board animation, then let the defender decide. */
    public boolean confirmShield(GameSnapshot landing, Model.MovementService.CaptureAttempt attempt) {
        GameSnapshot.PlayerView defender = landing.players().get(attempt.defenderId());
        Model.Cell cell = landing.board().pieceSquare(defender.color(),
            defender.pieces().get(attempt.pieceId()).progress()).cell();
        // Keep the prompt on the opposite side from the captured square.
        boolean right = cell.column() < landing.board().gridSize() / 2;
        JDialog question = questionDialog != null && questionDialog.isShowing() ? questionDialog : null;
        Point previousQuestionLocation = question == null ? null : question.getLocation();
        boolean questionWasEnabled = question != null && question.isEnabled();
        if (question != null) {
            placeAtSide(question, right);
            question.setEnabled(false);
        }
        try {
            game.display(landing);
            // A synchronous model decision, but the Swing event queue remains live during the walk.
            SecondaryLoop wait = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
            game.whenBoardSettled(() -> SwingUtilities.invokeLater(() -> {
                game.paintImmediately(0, 0, game.getWidth(), game.getHeight());
                wait.exit();
            }));
            wait.enter();
            if (!isDisplayable() || !game.isShowing()) return false;
            if (question != null) question.setEnabled(questionWasEnabled);
            return choose("Capture shield", "Use your shield?",
                text(Bidi.isolate(attempt.defenderName()) + ", " + Bidi.isolate(attempt.attackerName())
                    + " landed on the same square as your piece " + (attempt.pieceId() + 1) + ". "
                    + "Use your one-time shield to keep both pieces on this square, or save it and return your piece to the castle."),
                new String[]{"Save shield", "Use shield"}, 1, right) == 1;
        } finally {
            if (question != null && question.isDisplayable()) {
                question.setLocation(previousQuestionLocation);
                question.setEnabled(questionWasEnabled);
            }
        }
    }

    private void placeAtSide(Window popup, boolean right) {
        Rectangle bounds = getBounds();
        int x = right ? bounds.x + Math.max(0, bounds.width - popup.getWidth() - 12) : bounds.x + 12;
        int y = bounds.y + Math.max(0, (bounds.height - popup.getHeight()) / 2);
        popup.setLocation(x, y);
    }
    public void afterBoardMoves(Runnable action) { game.whenBoardSettled(action); }
    /** Turns piece movement animation on or off (tests that play a whole game in one go turn it off). */
    public void setAnimated(boolean animated) { game.setAnimated(animated); }
    /** "Are you sure?" before leaving a game for the main menu; true when the player chooses Exit. */
    public boolean confirmExit(boolean pending, boolean saved) {
        String message = !saved
            ? "Could not save your latest progress. If you exit, you may lose progress."
            : pending
                ? "This roll is unfinished. Continue saved game will take you back to before this roll. Finish the move first to keep it."
                : "Your progress is saved. Choose Continue saved game on the main menu to resume here.";
        return choose("Exit game", "Are you sure you want to exit?", text(message),
            new String[]{"Keep playing", "Exit"}, saved && !pending ? 1 : 0) == 1;
    }
    public boolean confirmNewGame() {
        return choose("Start a new game", "Leave this game?", text("Set up a new game? The current game will be lost.", Theme.MUTED),
            new String[]{"Keep playing", "Leave game"}, 1) == 1;
    }
    /**
     * Asks the question for the square the piece landed on. The window stays until the player answers
     * and presses Continue; the controller then applies the effect. Closing is only possible after answering.
     */
    public void showQuestion(Question question, GameActions actions) { showQuestion(question, actions, 0); }

    /**
     * Same, with a time limit: when {@code seconds} is above 0 a countdown runs in the window, and if it
     * reaches zero before an answer is confirmed, a wrong answer is sent for the player (Medium 60 s, Hard 30 s).
     */
    public void showQuestion(Question question, GameActions actions, int seconds) {
        if (questionDialog != null && questionDialog.isShowing()) {
            // The answer moved the piece onto another question square: ask it after Continue, so the result stays readable.
            if (activeAnswered) nextQuestion = () -> showQuestion(question, actions, seconds);
            return;
        }
        clearQuestion();
        activeQuestionId = question.id();
        JDialog dialog = new JDialog(this, "Question · " + question.difficulty(), true);
        dialog.setName("questionDialog");
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        questionDialog = dialog;

        JPanel dialogContent = Theme.feltPanel(new BorderLayout(10, 10));
        dialogContent.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BRASS, 1), new EmptyBorder(18, 20, 18, 20)));
        int n = Math.abs(Model.QuestionEffect.steps(question.difficulty(), true));
        JLabel level = Theme.label(question.difficulty().toString().toUpperCase(java.util.Locale.ROOT) + " QUESTION  ·  RIGHT +" + n
            + "  ·  WRONG −" + n, 11.5f, Fonts.Weight.SEMIBOLD, Theme.BRASS_LIGHT);
        level.setName("questionLevel");
        JPanel top = new JPanel(new BorderLayout(12, 0)); top.setOpaque(false);
        top.add(level, BorderLayout.CENTER);
        JLabel countdown = Theme.label(" ", 14f, Fonts.Weight.SEMIBOLD, Theme.TEXT);
        countdown.setName("questionTimer");
        countdown.setVisible(seconds > 0);
        top.add(countdown, BorderLayout.EAST);
        dialogContent.add(top, BorderLayout.NORTH);

        // One button, two steps: "Confirm answer" sends the picked answer, then "Continue" closes the window.
        JButton continueButton = Theme.button("continueQuestion", "Confirm answer", Theme.Kind.PRIMARY);
        continueButton.setEnabled(false);
        continueButton.setPreferredSize(new Dimension(180, 44));
        continueButton.addActionListener(e -> {
            if (questionPanel.hasChoice()) { questionPanel.confirmChoice(); return; }   // step 1: send the answer
            if (questionDialog == dialog) clearQuestion(); else dialog.dispose();      // step 2: close
        });
        questionPanel.setChoiceListener(choice -> {
            continueButton.setEnabled(true);
            dialog.getRootPane().setDefaultButton(continueButton);   // Enter confirms the picked answer
        });
        int[] left = {seconds};
        Runnable showTime = () -> {
            countdown.setText(String.format("Time left  %d:%02d", left[0] / 60, left[0] % 60));
            countdown.setForeground(left[0] <= 10 ? Theme.ERROR : Theme.TEXT);   // the last ten seconds in red
            countdown.getAccessibleContext().setAccessibleName(left[0] + " seconds left to answer");
        };
        questionTimer = new javax.swing.Timer(1000, e -> {
            left[0]--;
            showTime.run();
            if (left[0] > 0) return;
            ((javax.swing.Timer) e.getSource()).stop();
            timedOut = true;
            questionPanel.timeUp((question.correctIndex() + 1) % 4);   // counts exactly like a wrong answer
        });
        if (seconds > 0) { showTime.run(); questionTimer.start(); }
        questionPanel.showQuestion(question.prompt(), question.options(), answerIndex -> {
            questionTimer.stop();
            continueButton.setText("Continue");
            continueButton.setEnabled(true);
            dialog.getRootPane().setDefaultButton(continueButton);
            if (timedOut) actions.questionExpired(question.id(), answerIndex);
            else actions.answerQuestion(question.id(), answerIndex);
        });
        dialogContent.add(questionPanel, BorderLayout.CENTER);
        // Pause: the countdown stops and the question is hidden, so pausing cannot be used to think longer.
        JButton pauseButton = Theme.button("pauseQuestion", "Pause", Theme.Kind.GHOST);
        pauseButton.setPreferredSize(new Dimension(120, 44));
        pauseButton.addActionListener(e -> actions.setPaused(!actions.paused()));
        JPanel pausedNote = Theme.column();
        JLabel pausedTitle = Theme.label("Paused", 26f, Fonts.Weight.BOLD, Theme.TEXT);
        JLabel pausedHint = Theme.label("The question is hidden and the timer is stopped. Press Resume to go on.", 13f, Fonts.Weight.REGULAR, Theme.MUTED);
        pausedTitle.setAlignmentX(0.5f); pausedHint.setAlignmentX(0.5f);
        pausedNote.add(Box.createVerticalGlue()); pausedNote.add(pausedTitle); pausedNote.add(Box.createVerticalStrut(8)); pausedNote.add(pausedHint); pausedNote.add(Box.createVerticalGlue());
        pausedNote.setName("questionPaused");
        boolean[] continueWasOn = {false};
        questionPause = on -> {
            pauseButton.setText(on ? "Resume" : "Pause");
            if (on) {
                questionTimer.stop();
                continueWasOn[0] = continueButton.isEnabled();
                continueButton.setEnabled(false);
                dialogContent.remove(questionPanel); dialogContent.add(pausedNote, BorderLayout.CENTER);
            } else {
                dialogContent.remove(pausedNote); dialogContent.add(questionPanel, BorderLayout.CENTER);
                continueButton.setEnabled(continueWasOn[0]);
                if (seconds > 0 && !questionPanel.isAnswered() && left[0] > 0) questionTimer.start();
            }
            dialogContent.revalidate(); dialogContent.repaint();
        };
        JPanel south = new JPanel(new BorderLayout()); south.setOpaque(false);
        south.add(pauseButton, BorderLayout.WEST);
        south.add(continueButton, BorderLayout.EAST);
        dialogContent.add(south, BorderLayout.SOUTH);
        dialog.setContentPane(dialogContent);
        dialog.pack();
        dialog.setSize(Math.max(540, dialog.getWidth()), Math.max(420, dialog.getHeight()));
        dialog.setLocationRelativeTo(this);
        actions.questionShown(question);
        dialog.setVisible(true);
        if (questionDialog == dialog) clearQuestion();   // closed some other way: never leave a stale question behind
        Runnable next = nextQuestion;
        nextQuestion = null;
        if (next != null) next.run();
    }

    /** Shows the result of the answer inside the open question window. */
    public void questionAnswered(boolean correct, int correctIndex, int chosen, String message) {
        activeAnswered = true;
        if (timedOut) questionPanel.showResult(false, correctIndex, -1, "Time's up! " + message);
        else questionPanel.showResult(correct, correctIndex, chosen, message);
    }

public void clearQuestion() {

    if (questionDialog != null) {
        questionDialog.dispose();
        questionDialog = null;
    }

    activeQuestionId = null;
    activeAnswered = false;
    timedOut = false;
    questionPause = null;
    if (questionTimer != null) questionTimer.stop();
    questionPanel.clearQuestion();
}
private void showMatchComplete(GameSnapshot snapshot) {
    // Podium, a compliment for every player, match time and confetti; the fanfare is the WIN sound.
    MatchCelebration celebration = new MatchCelebration(snapshot);
    String heading = MatchCelebration.headline(MatchCelebration.places(snapshot.players(), snapshot.ranking()));
    int choice = choose("Match Complete", heading, celebration,
            new String[]{"View board", "New game", "Learning dashboard"}, 1);
    if (choice == 1) actions.newGame();
    if (choice == 2) actions.reviewAnswers();
}

    public void showLearning(java.util.List<GameSnapshot.PlayerView> players,
                             java.util.List<Model.LearningReport.Attempt> attempts) {
        JDialog dialog = new JDialog(this, "Learning dashboard", true);
        dialog.setName("learningDialog");
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setContentPane(new LearningDashboard(players, attempts, dialog::dispose));
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        dialog.setSize(Math.min(876, bounds.width), Math.min(654, bounds.height));
        dialog.setMinimumSize(new Dimension(Math.min(740, bounds.width), Math.min(580, bounds.height)));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    /** A wrapped paragraph for dialogs. */
    public static JComponent text(String text) { return text(text, Theme.MUTED); }

    /** The main window that holds a component. */
    static MainWindow of(Component c) { return (MainWindow) SwingUtilities.getWindowAncestor(c); }

    // ------------------------------------------------------------------ question management

    /** Asks for the admin password, or (first use) asks the admin to choose one. Stays open until done or cancelled. */
    public void showAdminLogin(boolean firstUse) {
        if (adminLogin != null) adminLogin.dispose();
        JDialog dialog = new JDialog(this, firstUse ? "Create the admin password" : "Admin login", true);
        dialog.setName("adminLoginDialog");
        JPanel root = Theme.feltPanel(new BorderLayout(0, 16));
        root.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BRASS, 1), new EmptyBorder(24, 28, 22, 28)));
        JPanel top = Theme.column();
        top.add(Theme.label(firstUse ? "Create the admin password" : "Admin login", 22f, Fonts.Weight.BOLD, Theme.TEXT));
        top.add(Box.createVerticalStrut(8));
        top.add(text(firstUse
            ? "Question management shows every answer, so it is for admins only. Choose a password with at least "
                + Model.AdminAuth.MIN_LENGTH + " characters, a letter and a digit. Only a protected hash of it is saved."
            : "Question management shows every answer, so it is for admins only."));
        top.add(Box.createVerticalStrut(16));
        JPasswordField password = passwordField("adminPassword", "Admin password");
        JPasswordField repeat = passwordField("adminPasswordRepeat", "Repeat the password");
        top.add(fieldRow(firstUse ? "NEW PASSWORD" : "PASSWORD", password));
        if (firstUse) { top.add(Box.createVerticalStrut(10)); top.add(fieldRow("REPEAT IT", repeat)); }
        top.add(Box.createVerticalStrut(10));
        adminLoginError = Theme.label(" ", 13.5f, Fonts.Weight.MEDIUM, Theme.ERROR);
        adminLoginError.setName("adminLoginError");
        top.add(adminLoginError);
        root.add(top, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)); buttons.setOpaque(false);
        JButton cancel = Theme.button("adminCancel", "Cancel", Theme.Kind.GHOST);
        JButton go = Theme.button("adminLogin", firstUse ? "Create and log in" : "Log in", Theme.Kind.PRIMARY);
        for (JButton b : new JButton[]{cancel, go}) b.setPreferredSize(new Dimension(Math.max(130, b.getPreferredSize().width + 8), 44));
        cancel.addActionListener(e -> dialog.dispose());
        go.addActionListener(e -> {
            adminLoginError.setText(" ");
            dialog.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            try {
                if (firstUse) actions.adminSetUp(password.getPassword(), repeat.getPassword());
                else actions.adminLogin(password.getPassword());
            } finally {
                dialog.setCursor(Cursor.getDefaultCursor());
                password.setText(""); repeat.setText("");
                if (dialog.isDisplayable()) password.requestFocusInWindow();
            }
        });
        buttons.add(cancel); buttons.add(go);
        root.add(buttons, BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(go);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setContentPane(root);
        dialog.pack();
        dialog.setSize(Math.max(460, dialog.getWidth()), dialog.getHeight());
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(this);
        adminLogin = dialog;
        dialog.setVisible(true);
        adminLogin = null;
    }

    public void adminLoginError(String message) { if (adminLoginError != null) adminLoginError.setText(message == null ? " " : message); }
    public void closeAdminLogin() { if (adminLogin != null) adminLogin.dispose(); }

    /** Question management with the given questions; {@code damaged} when the question file cannot be used. */
    public void showAdmin(java.util.List<Model.Question> questions, String file, String message, boolean error, boolean damaged) {
        timer.stop(); admin.show(questions, file, message, error, damaged); cards.show(content, "admin");
    }
    public void showQuestionStatistics(java.util.List<Model.QuestionStatisticsStore.Row> rows, String problem) {
        timer.stop(); admin.showStatistics(rows, problem); cards.show(content, "admin");
    }
    public void selectQuestion(String id) { admin.select(id); }
    public void adminMessage(String message, boolean error) { admin.message(message, error); }
    AdminPanel adminPanel() { return admin; }

    private static JPasswordField passwordField(String name, String accessible) {
        JPasswordField f = new JPasswordField(18) {
            private static final long serialVersionUID = 1L;
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.TABLE);
                g.fill(new java.awt.geom.RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        f.setName(name);
        f.getAccessibleContext().setAccessibleName(accessible);
        f.setOpaque(false);
        f.setBorder(new Theme.FieldBorder());
        f.setForeground(Theme.TEXT); f.setCaretColor(Theme.TEXT);
        f.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 16f));
        f.setPreferredSize(new Dimension(380, 44));
        f.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { f.repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { f.repaint(); }
        });
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        return f;
    }

    private static JComponent fieldRow(String caption, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(0, 4)); row.setOpaque(false);
        JLabel l = Theme.label(caption, 11f, Fonts.Weight.SEMIBOLD, Theme.BRASS_LIGHT);
        l.setLabelFor(field);
        row.add(l, BorderLayout.NORTH); row.add(field, BorderLayout.CENTER);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        return row;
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
    public int choose(String title, String heading, JComponent body, String[] options, int primary) {
        return choose(title, heading, body, options, primary, null);
    }

    private int choose(String title, String heading, JComponent body, String[] options, int primary, Boolean right) {
        Window owner = questionDialog != null && questionDialog.isShowing() ? questionDialog : this;
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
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
        if (right == null) dialog.setLocationRelativeTo(this); else placeAtSide(dialog, right);
        dialog.setVisible(true);
        return result[0];
    }

    /** A player colour dot used as a label icon. */
        @SuppressWarnings("unused")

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
