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
    private final JLabel clock = Theme.label("00:00:00", 20f, Fonts.Weight.SEMIBOLD, Theme.TEXT);
    private final JLabel current = Theme.label(" ", 22f, Fonts.Weight.SEMIBOLD, Theme.TEXT);
    private final JLabel turnNote = Theme.label(" ", 13f, Fonts.Weight.REGULAR, Theme.MUTED);
    private final Dot turnDot = new Dot(14);
    private final DiceView dieView = new DiceView(DiceView.Kind.STANDARD);
    private final JLabel die = Theme.label("–", 30f, Fonts.Weight.BOLD, Theme.TEXT);
    private final JLabel last = Theme.label("No roll yet", 13f, Fonts.Weight.REGULAR, Theme.MUTED);
    private final JButton roll = Theme.button("roll", "Roll die", Theme.Kind.PRIMARY);
    private final JButton[] pieces = new JButton[4];
    private final JLabel[] playerNames = new JLabel[4], playerStats = new JLabel[4];
    private final Dot[] playerDots = new Dot[4];
    private final JPanel[] playerRows = new JPanel[4];
    private final Theme.MessageArea status = new Theme.MessageArea(3, 20, Fonts.Weight.REGULAR, 14f);
    private int currentPlayerId;
    private boolean rollRequested;

    public GamePanel(GameActions actions) {
        super(new BorderLayout()); setBackground(Theme.TABLE);

        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        top.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE_SOFT), new EmptyBorder(8, 20, 8, 20)));
        JLabel level = Theme.label("EASY", 12.5f, Fonts.Weight.SEMIBOLD, Theme.FOCUS);
        level.getAccessibleContext().setAccessibleName("Difficulty: Easy");
        top.add(level, BorderLayout.WEST);
        clock.setName("gameClock"); clock.setHorizontalAlignment(SwingConstants.CENTER);
        clock.getAccessibleContext().setAccessibleName("Game time");
        top.add(clock, BorderLayout.CENTER);
        JButton restart = Theme.button("newGameFromBoard", "New game", Theme.Kind.GHOST);
        restart.setPreferredSize(new Dimension(116, 38));
        restart.addActionListener(e -> actions.newGame());
        top.add(restart, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        board = new BoardPanel(actions::selectPiece);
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
            pieceGrid.add(pieces[i]);
        }
        pieceGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42)); pieceGrid.setPreferredSize(new Dimension(280, 42));
        turnBox.add(pieceGrid);
        turn.add(turnBox);
        turn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 290));
        rail.add(turn);
        rail.add(Box.createVerticalStrut(10));

        // Messages: always laid out left to right, so a message that starts with a Hebrew name stays in order.
        Theme.Card messages = new Theme.Card(new BorderLayout(), null, Theme.LINE_SOFT, 10, 14);
        status.setName("gameStatus"); status.setForeground(Theme.TEXT);
        status.getDocument().putProperty(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_LTR);
        status.getAccessibleContext().setAccessibleName("Game messages");
        messages.add(status);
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
        rail.add(Box.createVerticalGlue());
        add(rail, BorderLayout.EAST);
    }

    public void display(GameSnapshot snapshot) {
        currentPlayerId = snapshot.currentPlayer();
        GameSnapshot.PlayerView active = snapshot.players().get(currentPlayerId);
        PlayerColor color = active.color();
        Theme.setText(current, Bidi.isolate(active.name()), Fonts.Weight.SEMIBOLD, 22f);
        current.setForeground(Theme.text(color)); current.setToolTipText(active.name());
        turnDot.color = Theme.piece(color); turnDot.repaint();
        boolean ready = snapshot.phase() == TurnPhase.READY_TO_ROLL;
        turnNote.setText(color.label() + "'s turn · " + (ready ? "roll the die" : "choose a highlighted piece"));

        for (int i = 0; i < 4; i++) {
            boolean shown = i < snapshot.players().size();
            playerRows[i].setVisible(shown);
            if (!shown) continue;
            GameSnapshot.PlayerView p = snapshot.players().get(i);
            long out = p.pieces().stream().filter(piece -> !piece.inCastle()).count();
            boolean isCurrent = i == currentPlayerId;
            Theme.setText(playerNames[i], Bidi.isolate(p.name()), isCurrent ? Fonts.Weight.BOLD : Fonts.Weight.MEDIUM, 14.5f);
            playerNames[i].setForeground(isCurrent ? Theme.TEXT : Theme.MUTED);
            playerNames[i].setToolTipText(p.name() + " (" + p.color().label() + ")" + (isCurrent ? ", current player" : ""));
            playerStats[i].setText(out + " of 4 out");
            playerDots[i].color = Theme.piece(p.color()); playerDots[i].ring = isCurrent; playerDots[i].repaint();
        }

        int value = snapshot.lastRoll();
        die.setText(value == 0 ? "–" : Integer.toString(value));
        if (value >= 1 && value <= 6 && rollRequested) dieView.rollTo(value); else dieView.setValue(value >= 0 && value <= 6 ? value : 0);
        rollRequested = false;
        last.setText(snapshot.lastRollPlayer() < 0 ? "No roll yet" : "Rolled by " + Bidi.isolate(snapshot.players().get(snapshot.lastRollPlayer()).name()));
        last.setFont(Fonts.forText(last.getText(), Fonts.Weight.REGULAR, 13f));

        roll.setEnabled(ready);
        roll.setText(ready ? "Roll die" : "Choose a piece first");
        roll.setDisplayedMnemonicIndex(ready ? 0 : -1);   // underline R only while Alt+R can roll
        for (int i = 0; i < pieces.length; i++) {
            pieces[i].setEnabled(snapshot.phase() == TurnPhase.AWAITING_SELECTION && snapshot.availablePieces().contains(i));
            pieces[i].setToolTipText("Piece " + (i + 1) + (active.pieces().get(i).inCastle() ? ", in the castle" : ", on the board"));
        }
        String message = snapshot.message() == null ? "" : snapshot.message();
        status.setText(message); status.setCaretPosition(0);
        ((AbstractDocument) status.getDocument()).putProperty(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_LTR);
        updateClock(snapshot.elapsedSeconds());
        board.display(snapshot);
    }

    public void updateClock(long seconds) { clock.setText(GameClock.format(seconds)); }

    /** Small colour dot; with a ring for the current player. */
    private static final class Dot extends JComponent {
        private static final long serialVersionUID = 1L;
        Color color = Theme.LINE; boolean ring;
        Dot(int size) { setPreferredSize(new Dimension(size + 4, size + 4)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float s = Math.min(getWidth(), getHeight()) - 4, x = (getWidth() - s) / 2f, y = (getHeight() - s) / 2f;
            g.setColor(color); g.fill(new Ellipse2D.Float(x, y, s, s));
            if (ring) { g.setColor(Theme.TEXT); g.setStroke(new BasicStroke(1.5f)); g.draw(new Ellipse2D.Float(x - 1.5f, y - 1.5f, s + 3, s + 3)); }
            g.dispose();
        }
    }
}
