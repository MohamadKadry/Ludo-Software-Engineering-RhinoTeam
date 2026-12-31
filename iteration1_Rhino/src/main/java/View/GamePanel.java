package View;

import Model.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.AbstractDocument;
import java.awt.*;
import java.awt.font.TextAttribute;
import java.awt.geom.Ellipse2D;

/** Game screen: board plus a side rail with the turn, die, controls, players and messages. Shows snapshots only. */
public final class GamePanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final BoardPanel board;
    private final GameStatePublisher publisher = new GameStatePublisher();
    private final JLabel level = Theme.label("EASY", 12.5f, Fonts.Weight.SEMIBOLD, Theme.FOCUS);
    private final JLabel boostDie = Theme.label("-", 18f, Fonts.Weight.BOLD, Theme.TEXT);
    private final JLabel boostCaption = Theme.label("Boost die", 12f, Fonts.Weight.REGULAR, Theme.MUTED);
    private final JLabel boostSum = Theme.label("Not rolled yet", 15f, Fonts.Weight.SEMIBOLD, Theme.TEXT);
    private final DiceView boostView = new DiceView(DiceView.Kind.BOOST), ultraView = new DiceView(DiceView.Kind.ULTRABOOST);
    private final JPanel boostRow = new JPanel(new BorderLayout(12, 0));
    private final JTextArea rankingArea = new Theme.MessageArea(2, 20, Fonts.Weight.REGULAR, 13f);
    private final JLabel clock = Theme.label("00:00:00", 20f, Fonts.Weight.SEMIBOLD, Theme.TEXT);
    private final JLabel current = Theme.label(" ", 22f, Fonts.Weight.SEMIBOLD, Theme.TEXT);
    private final JLabel turnNote = Theme.label(" ", 13f, Fonts.Weight.REGULAR, Theme.MUTED);
    private final Dot turnDot = new Dot(14);
    private final DiceView dieView = new DiceView(DiceView.Kind.STANDARD);
    private final JLabel die = Theme.label("–", 30f, Fonts.Weight.BOLD, Theme.TEXT);
    private final JLabel last = Theme.label("No roll yet", 13f, Fonts.Weight.REGULAR, Theme.MUTED);
    private final JButton timeline = Theme.button("timeline", "Timeline", Theme.Kind.SECONDARY);
    private final JButton learning = Theme.button("learning", "Learning dashboard", Theme.Kind.PRIMARY);
    private final JButton roll = Theme.button("roll", "Roll die", Theme.Kind.PRIMARY);
    private final JButton[] pieces = new JButton[4];
    private final JLabel[] playerNames = new JLabel[4], playerStats = new JLabel[4];
    private final Dot[] playerDots = new Dot[4];
    private final JPanel[] playerRows = new JPanel[4];
    private final Theme.MessageArea status = new Theme.MessageArea(3, 20, Fonts.Weight.REGULAR, 14f);
    private int currentPlayerId;
    private String levelName;
    private GameSnapshot shown;
    private boolean rollRequested;
    private final JButton pause = Theme.button("pauseToggle", "Pause", Theme.Kind.GHOST);
    private final JButton exit = Theme.button("exitGame", "Exit", Theme.Kind.GHOST);
    private boolean paused;
    /** Which of Roll die and the piece buttons were enabled when the game was paused, to restore on Resume. */
    private final boolean[] enabledBeforePause = new boolean[5];
    /** After 10 quiet seconds, Roll die or the pieces that can move pulse to show the next step. */
    private final IdleHint idleHint;

    public GamePanel(GameActions actions) {
        super(new BorderLayout()); setBackground(Theme.TABLE);

        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        top.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE_SOFT), new EmptyBorder(8, 20, 8, 20)));
        level.getAccessibleContext().setAccessibleName("Difficulty: Easy");
        JPanel options = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        options.setOpaque(false);
        JCheckBox symbols = new JCheckBox("Shapes");
        symbols.setName("colorBlindMode");
        symbols.setOpaque(false);
        symbols.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13f));
        symbols.setForeground(Theme.TEXT);
        symbols.setToolTipText("Color blind mode: match the shapes. Questions: E = Easy, M = Medium, H = Hard.");
        symbols.getAccessibleContext().setAccessibleName("Color blind mode: show team shapes");
        options.add(level); options.add(symbols);
        top.add(options, BorderLayout.WEST);
        clock.setName("gameClock"); clock.setHorizontalAlignment(SwingConstants.CENTER);
        clock.getAccessibleContext().setAccessibleName("Game time");
        top.add(clock, BorderLayout.CENTER);
        exit.setPreferredSize(new Dimension(116, 38));
        exit.getAccessibleContext().setAccessibleDescription("Leaves the game and goes back to the main menu");
        exit.addActionListener(e -> actions.exitGame());
        JButton sound = Theme.button("soundToggle", actions.soundOn() ? "Sound: On" : "Sound: Off", Theme.Kind.GHOST);
        sound.setPreferredSize(new Dimension(116, 38));
        sound.getAccessibleContext().setAccessibleDescription("Turns the game sounds on or off");
        sound.addActionListener(e -> {
            boolean on = !actions.soundOn();
            actions.setSoundOn(on);
            sound.setText(on ? "Sound: On" : "Sound: Off");
        });
        pause.setPreferredSize(new Dimension(104, 38));
        pause.setMnemonic('P');
        pause.getAccessibleContext().setAccessibleDescription("Stops the game clock and the question timer until Resume");
        pause.addActionListener(e -> actions.setPaused(!actions.paused()));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); right.setOpaque(false);
        learning.setVisible(false);
        learning.addActionListener(e -> actions.reviewAnswers());
        right.add(ThemeSwitch.button()); right.add(learning); right.add(pause); right.add(sound); right.add(exit);
        top.add(right, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        board = new BoardPanel(actions::selectPiece);
        symbols.addActionListener(e -> {
            board.setSymbols(symbols.isSelected());
            turnDot.symbols = symbols.isSelected();
            for (Dot dot : playerDots) dot.symbols = symbols.isSelected();
            repaint();
        });
        JPanel boardWrap = new JPanel(new BorderLayout()); boardWrap.setOpaque(false);
        boardWrap.setBorder(new EmptyBorder(12, 12, 12, 4));
        boardWrap.add(board);
        add(boardWrap, BorderLayout.CENTER);

        JPanel rail = Theme.column();
        rail.setBorder(new EmptyBorder(12, 8, 12, 16));
        rail.setPreferredSize(new Dimension(330, 10));

        // Turn, die and controls
        Theme.Card turn = new Theme.Card(new BorderLayout(), Theme.PANEL, null, 14, 16);
        JPanel turnBox = Theme.column();
        JPanel who = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); who.setOpaque(false);
        current.setName("currentPlayer");
        who.add(turnDot); who.add(current);
        turnBox.add(who);
        turnNote.setBorder(new EmptyBorder(2, 22, 0, 0));
        turnBox.add(turnNote);
        turnBox.add(Box.createVerticalStrut(12));

        JPanel diceRow = new JPanel(new BorderLayout(14, 0)); diceRow.setOpaque(false);
        dieView.setPreferredSize(new Dimension(68, 68));
        diceRow.add(dieView, BorderLayout.WEST);
        JPanel dieText = Theme.column();
        die.setName("dieResult"); die.getAccessibleContext().setAccessibleName("Die result");
        dieText.add(Box.createVerticalStrut(6)); dieText.add(die); dieText.add(last);
        diceRow.add(dieText, BorderLayout.CENTER);
        diceRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
        turnBox.add(diceRow);

        // Boost / UltraBoost die (Medium and Hard only): the multiplier and the multiplied result.
        boostRow.setOpaque(false); boostRow.setName("boostRow");
        boostRow.setToolTipText("Pieces on the shared route move by the multiplied result. "
            + "Leaving the castle and moving in the home path use the step die only.");
        JPanel boostDice = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); boostDice.setOpaque(false);
        for (DiceView view : new DiceView[]{boostView, ultraView}) {
            view.setPreferredSize(new Dimension(46, 46)); boostDice.add(view);
        }
        boostView.setName("boostDie"); ultraView.setName("ultraBoostDie");
        boostRow.add(boostDice, BorderLayout.WEST);
        JPanel boostText = Theme.column();
        boostSum.setName("boostTotal"); boostSum.getAccessibleContext().setAccessibleName("Boosted move");
        boostText.add(boostCaption); boostText.add(boostSum);
        boostRow.add(boostText, BorderLayout.CENTER);
        boostDie.setName("boostDieResult"); boostDie.getAccessibleContext().setAccessibleName("Boost multiplier");
        boostRow.add(boostDie, BorderLayout.EAST);
        boostRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        boostRow.setVisible(false);
        turnBox.add(Box.createVerticalStrut(8));
        turnBox.add(boostRow);
        turnBox.add(Box.createVerticalStrut(12));

        roll.setMnemonic('R');
        roll.addActionListener(e -> { rollRequested = true; actions.roll(); });
        roll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46)); roll.setPreferredSize(new Dimension(280, 46));
        turnBox.add(roll);
        turnBox.add(Box.createVerticalStrut(10));

        JPanel pieceGrid = new JPanel(new GridLayout(1, 4, 8, 0)); pieceGrid.setOpaque(false);
        for (int i = 0; i < pieces.length; i++) {
            final int id = i;
            pieces[i] = Theme.button("piece" + i, Integer.toString(i + 1), Theme.Kind.SECONDARY);
            pieces[i].getAccessibleContext().setAccessibleName("Piece " + (i + 1));
            pieces[i].addActionListener(e -> actions.selectPiece(currentPlayerId, id));
            JButton button = pieces[i];
            button.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseEntered(java.awt.event.MouseEvent e) { if (button.isEnabled()) board.previewPiece(id); }
                @Override public void mouseExited(java.awt.event.MouseEvent e) { board.previewPiece(-1); }
            });
            button.addFocusListener(new java.awt.event.FocusAdapter() {
                @Override public void focusGained(java.awt.event.FocusEvent e) { board.previewPiece(id); }
                @Override public void focusLost(java.awt.event.FocusEvent e) { board.previewPiece(-1); }
            });
            pieceGrid.add(pieces[i]);
        }
        pieceGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42)); pieceGrid.setPreferredSize(new Dimension(280, 42));
        idleHint = new IdleHint(this, () -> java.util.List.of(roll, pieces[0], pieces[1], pieces[2], pieces[3]), on -> board.setIdleHint(on));
        turnBox.add(pieceGrid);
        turn.add(turnBox);
        turn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 350));
        rail.add(turn);
        rail.add(Box.createVerticalStrut(10));

        // Messages: always laid out left to right, so a message that starts with a Hebrew name stays in order.
        Theme.Card messages = new Theme.Card(new BorderLayout(), null, Theme.LINE_SOFT, 10, 14);
        status.setName("gameStatus"); status.setForeground(Theme.TEXT);
        status.getDocument().putProperty(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_LTR);
        status.getAccessibleContext().setAccessibleName("Game messages");
        messages.add(status);
        // Wrapping text has no measured width on first layout. Keep it from pushing the timeline off screen.
        messages.setMinimumSize(new Dimension(180, 58));
        messages.setPreferredSize(new Dimension(300, 78));
        messages.setMaximumSize(new Dimension(Integer.MAX_VALUE, 86));
        rail.add(messages);
        rail.add(Box.createVerticalStrut(10));

        // Players
        Theme.Card players = new Theme.Card(new GridLayout(4, 1, 0, 2), Theme.PANEL, null, 10, 14);
        for (int i = 0; i < 4; i++) {
            playerRows[i] = new JPanel(new BorderLayout(8, 0)); playerRows[i].setOpaque(false);
            playerDots[i] = new Dot(10);
            playerNames[i] = Theme.label(" ", 14.5f, Fonts.Weight.MEDIUM, Theme.TEXT);
            playerStats[i] = Theme.label(" ", 13f, Fonts.Weight.REGULAR, Theme.MUTED);
            JPanel left = new JPanel(new BorderLayout(8, 0)); left.setOpaque(false);
            left.add(playerDots[i], BorderLayout.WEST); left.add(playerNames[i], BorderLayout.CENTER);
            playerRows[i].add(left, BorderLayout.CENTER); playerRows[i].add(playerStats[i], BorderLayout.EAST);
            players.add(playerRows[i]);
        }
        players.setMaximumSize(new Dimension(Integer.MAX_VALUE, 124));
        rail.add(players);
        rail.add(Box.createVerticalStrut(10));
        rankingArea.setName("playerRanking");
        rankingArea.getAccessibleContext().setAccessibleName("Player ranking");
        JScrollPane ranks = new JScrollPane(rankingArea);
        ranks.setBorder(null); ranks.setOpaque(false); ranks.getViewport().setOpaque(false); rankingArea.setForeground(Theme.MUTED);
        ranks.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        JPanel rankHeader = new JPanel(new BorderLayout());
        rankHeader.setOpaque(false);
        rankHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        rankHeader.add(Theme.label("Player ranking", 13f, Fonts.Weight.SEMIBOLD, Theme.TEXT), BorderLayout.WEST);
        timeline.setPreferredSize(new Dimension(112, 30));
        timeline.setToolTipText("Review recent rolls, moves and answers");
        timeline.addActionListener(e -> {
            if (shown == null) return;
            boolean resume = !shown.finished() && !actions.paused();
            if (resume) actions.setPaused(true);
            try { TimelineDialog.show(this, actions.timeline()); }
            finally { if (resume) actions.setPaused(false); }
        });
        rankHeader.add(timeline, BorderLayout.EAST);
        rail.add(rankHeader);
        rail.add(ranks);
        rail.add(Box.createVerticalGlue());
        publisher.addObserver(this::updatePlayerProgress);
        publisher.addObserver(this::updateRanking);
        add(rail, BorderLayout.EAST);
    }

    /** The name shown at the top left: a level, or "Custom" for a game with the players' own rules (null: from the board). */
    void setLevelName(String name) { levelName = name; }
    // for tests: what the board screen shows now
    Model.Board lastBoard() { return shown == null ? null : shown.board(); }
    int boardSnapshotSize() { return shown == null ? 0 : shown.board().gridSize(); }
    JLabel levelLabel() { return level; }

    public void display(GameSnapshot snapshot) {
        shown = snapshot;
        learning.setVisible(snapshot.finished());
        pause.setVisible(!snapshot.finished());
        boolean shieldWaiting = snapshot.phase() == TurnPhase.AWAITING_SHIELD;
        timeline.setEnabled(!shieldWaiting && snapshot.phase() != TurnPhase.AWAITING_ANSWER);
        pause.setEnabled(!shieldWaiting);
        exit.setEnabled(!shieldWaiting);
        level.setText(levelName != null ? levelName.toUpperCase(java.util.Locale.ROOT) : switch (snapshot.board().gridSize()) {
            case 15 -> "EASY";
            case 17 -> "MEDIUM";
            default -> "HARD";
        });
        level.getAccessibleContext().setAccessibleName("Difficulty: " + level.getText());
        currentPlayerId = snapshot.currentPlayer();
        GameSnapshot.PlayerView active = snapshot.players().get(currentPlayerId);
        PlayerColor color = active.color();
        Theme.setText(current, Bidi.isolate(active.name()), Fonts.Weight.SEMIBOLD, 22f);
        current.setForeground(Theme.text(color)); current.setToolTipText(active.name());
        turnDot.team = color; turnDot.color = Theme.piece(color); turnDot.repaint();
        boolean cpu = active.computer() && !snapshot.finished();
        boolean ready = snapshot.phase() == TurnPhase.READY_TO_ROLL;
        turnNote.setText(cpu && !shieldWaiting ? "Computer is playing" : switch (snapshot.phase()) {
            case READY_TO_ROLL -> color.label() + "'s turn · roll the die";
            case AWAITING_SELECTION -> "Hover to preview, click to move";
            case AWAITING_SURPRISE_TARGET -> "Surprise · pick an opponent's piece";
            case AWAITING_ANSWER -> "Question · answer to move";
            case AWAITING_SHIELD -> "Waiting for shield decision";
            case FINISHED -> "Match complete";
        });

        int value = snapshot.lastRoll();
        die.setText(value == 0 ? "–" : Integer.toString(value));
        if (value >= 1 && value <= 6 && rollRequested) dieView.rollTo(value); else dieView.setValue(value >= 0 && value <= 6 ? value : 0);
        showBoost(snapshot);
        rollRequested = false;
        last.setText(snapshot.lastRollPlayer() < 0 ? "No roll yet" : "Rolled by " + Bidi.isolate(snapshot.players().get(snapshot.lastRollPlayer()).name()));
        last.setFont(Fonts.forText(last.getText(), Fonts.Weight.REGULAR, 13f));

        roll.setEnabled(ready && !cpu);
        roll.setText(shieldWaiting ? "Waiting for shield..." : cpu ? "Computer is playing..." : ready ? (snapshot.bonusRollNext() ? "Roll UltraBoost turn" : "Roll die") : snapshot.finished() ? "Match complete"
            : snapshot.phase() == TurnPhase.AWAITING_SURPRISE_TARGET ? "Pick an opponent's piece"
            : snapshot.phase() == TurnPhase.AWAITING_ANSWER ? "Answer the question" : "Choose a piece first");
        roll.setDisplayedMnemonicIndex(ready && !cpu ? 0 : -1);   // underline R only while Alt+R can roll
        for (int i = 0; i < pieces.length; i++) {
            pieces[i].setEnabled(!cpu && snapshot.phase() == TurnPhase.AWAITING_SELECTION && snapshot.availablePieces().contains(i));
            pieces[i].setToolTipText("Piece " + (i + 1) + (active.pieces().get(i).inCastle() ? ", in the castle" : ", on the board"));
        }
        String message = snapshot.message() == null ? "" : snapshot.message();
        status.setText(message); status.setCaretPosition(0);
        ((AbstractDocument) status.getDocument()).putProperty(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_LTR);
        updateClock(snapshot.elapsedSeconds());
        board.display(snapshot);
        publisher.notifyObservers(snapshot);
        idleHint.activity();   // a new game state: the 10-second wait starts again
    }

    IdleHint idleHint() { return idleHint; }

    /** Paused: the board is covered, Roll die and the pieces are locked, and the button reads Resume. */
    void setPaused(boolean on) {
        if (on == paused) return;
        paused = on;
        pause.setText(on ? "Resume" : "Pause");
        pause.setDisplayedMnemonicIndex(0);
        JButton[] controls = {roll, pieces[0], pieces[1], pieces[2], pieces[3]};
        for (int i = 0; i < controls.length; i++) {
            if (on) { enabledBeforePause[i] = controls[i].isEnabled(); controls[i].setEnabled(false); }
            else controls[i].setEnabled(enabledBeforePause[i]);
        }
        board.setPaused(on);
        idleHint.activity();   // no "your move" hint while paused; the wait starts again on Resume
    }

    boolean isPaused() { return paused; }

    /** Shows the Boost / UltraBoost die and "step x multiplier = steps"; hidden on Easy. */
    private void showBoost(GameSnapshot snapshot) {
        DiceKind kind = snapshot.diceKind();
        boostRow.setVisible(kind.hasBoost());
        if (!kind.hasBoost()) return;
        boolean both = kind.hasSecondBoost(), ultra = kind == DiceKind.ULTRABOOST;
        DiceView view = ultra ? ultraView : boostView;
        boostView.setVisible(!ultra); ultraView.setVisible(ultra || both);
        boostCaption.setText(both ? "Boost + UltraBoost dice" : kind + " die");
        DiceRoll roll = snapshot.lastDice();
        if (roll == null || roll.kind() != kind) {
            view.setValue(0); if (both) ultraView.setValue(0); clearBoostResult(); boostSum.setText("Not rolled yet");
            return;
        }
        if (rollRequested) view.rollTo(roll.boostFace()); else view.setValue(roll.boostFace());
        if (both) { if (rollRequested) ultraView.rollTo(roll.ultraFace()); else ultraView.setValue(roll.ultraFace()); }
        displayBoostResult("\u00d7" + roll.multiplier());
        if (both)   // short, so it fits next to the two dice: "4 × (2+5) = 28"
            boostSum.setText(roll.step() + " \u00d7 (" + (roll.boostFace() - 1) + "+" + (roll.ultraFace() - 1) + ") = " + roll.boosted());
        else boostSum.setText(roll.step() + " \u00d7 " + roll.multiplier() + " = " + roll.boosted()
            + (roll.boosted() == 1 ? " step" : " steps"));
        boostSum.setToolTipText(roll.step() + " \u00d7 " + roll.multiplier() + " = " + roll.boosted() + " steps");
    }

    public void displayBoostResult(String result) {
        boostDie.setText(result);
    }

    public void clearBoostResult() {
        boostDie.setText("-");
    }

    private void updateRanking(GameSnapshot snapshot) {
        StringBuilder result = new StringBuilder();
        int position = 1;
        for (int id : snapshot.ranking()) {
            result.append(position++).append(". ")
                  .append(Bidi.isolate(snapshot.players().get(id).name())).append('\n');
        }
        rankingArea.setText(result.isEmpty() ? "No ranked players yet" : result.toString());
        rankingArea.setCaretPosition(0);
    }

    private void updatePlayerProgress(GameSnapshot snapshot) {
        for (int i = 0; i < 4; i++) {
            boolean shown = i < snapshot.players().size();
            playerRows[i].setVisible(shown);
            if (!shown) continue;
            GameSnapshot.PlayerView p = snapshot.players().get(i);
            int finishPosition = snapshot.board().finishProgress(p.color());
            long finished = p.pieces().stream().filter(piece -> piece.progress() == finishPosition).count();
            boolean isCurrent = i == currentPlayerId;
            Theme.setText(playerNames[i], Bidi.isolate(p.name()), isCurrent ? Fonts.Weight.BOLD : Fonts.Weight.MEDIUM, 14.5f);
            playerNames[i].setForeground(isCurrent ? Theme.TEXT : Theme.MUTED);
            playerNames[i].setToolTipText(p.name() + " (" + p.color().label() + ")" + (isCurrent ? ", current player" : ""));
            playerStats[i].setText(finished + "/4 finished" + (p.shieldAvailable() ? " · Shield ready" : "") + (snapshot.losesNextTurn().contains(i) ? " · skip" : ""));
            playerStats[i].setToolTipText((p.computer() ? "Computer · " : "")
                + (p.shieldAvailable() ? "One shield available" : "No shield available")
                + (snapshot.losesNextTurn().contains(i) ? " · skips next turn" : ""));
            playerDots[i].team = p.color(); playerDots[i].color = Theme.piece(p.color()); playerDots[i].ring = isCurrent; playerDots[i].repaint();
        }
    }

    /** Runs {@code action} when the pieces have finished walking. */
    public void animateComputerRoll() { rollRequested = true; }
    public void whenBoardSettled(Runnable action) { board.whenSettled(action); }
    /** Turns piece movement animation on or off. */
    public void setAnimated(boolean animated) { board.setAnimated(animated); }
    public void updateClock(long seconds) { clock.setText(GameClock.format(seconds)); }

    /** Small colour dot; with a ring for the current player. */
    private static final class Dot extends JComponent {
        private static final long serialVersionUID = 1L;
        Color color = Theme.LINE; boolean ring;
        PlayerColor team;
        boolean symbols;
        Dot(int size) { setPreferredSize(new Dimension(size + 4, size + 4)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float s = Math.min(getWidth(), getHeight()) - 4, x = (getWidth() - s) / 2f, y = (getHeight() - s) / 2f;
            if (symbols && team != null) BoardPanel.badge(g, team, getWidth()/2.0, getHeight()/2.0, s/2);
            else { g.setColor(color); g.fill(new Ellipse2D.Float(x, y, s, s)); }
            if (ring) { g.setColor(Theme.TEXT); g.setStroke(new BasicStroke(1.5f)); g.draw(new Ellipse2D.Float(x - 1.5f, y - 1.5f, s + 3, s + 3)); }
            g.dispose();
        }
    }
}
