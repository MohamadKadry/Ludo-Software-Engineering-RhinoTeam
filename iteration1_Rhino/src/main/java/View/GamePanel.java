package View;

import Model.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class GamePanel extends JPanel {
    private final BoardPanel board;
    private final JLabel title = Theme.label("Ludo", 20, true);
    private final JLabel clock = Theme.label("00:00:00", 18, true);
    private final JLabel current = Theme.label("", 22, true), die = Theme.label("-", 44, true);
    private final JLabel last = Theme.label("No roll yet", 13, false), phase = Theme.label("", 14, true);
    private final JLabel[] players = new JLabel[4];
    private final JButton[] pieces = new JButton[4];
    private final JButton roll = Theme.button("roll", "Roll die");
    private final JTextArea status = new JTextArea(4, 22);
    public GamePanel(GameActions actions) {
        super(new BorderLayout(14, 10)); setBorder(new EmptyBorder(12, 16, 12, 16)); setBackground(Theme.BACKGROUND);
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        top.add(title, BorderLayout.WEST);
        clock.setName("gameClock"); top.add(clock, BorderLayout.CENTER); clock.setHorizontalAlignment(SwingConstants.CENTER);
        JButton restart = Theme.button("newGameFromBoard", "New game"); restart.addActionListener(e -> actions.newGame()); top.add(restart, BorderLayout.EAST); add(top, BorderLayout.NORTH);
        board = new BoardPanel(actions::selectPiece); add(board, BorderLayout.CENTER);
        JPanel side = Theme.column(); side.setPreferredSize(new Dimension(300, 600));
        side.add(Theme.label("CURRENT PLAYER", 12, true)); current.setName("currentPlayer"); side.add(current); side.add(Box.createVerticalStrut(10));
        for (int i = 0; i < players.length; i++) { players[i] = Theme.label("", 14, false); side.add(players[i]); }
        side.add(Box.createVerticalStrut(18)); side.add(Theme.label("STANDARD DIE", 12, true)); die.setName("dieResult"); side.add(die); side.add(last);
        roll.setMnemonic('R'); roll.addActionListener(e -> actions.roll()); side.add(Box.createVerticalStrut(8)); side.add(roll);
        side.add(Box.createVerticalStrut(14)); side.add(phase); side.add(Theme.label("Choose one of your pieces", 13, false));
        JPanel pieceGrid = new JPanel(new GridLayout(2, 2, 6, 6)); pieceGrid.setOpaque(false); pieceGrid.setMaximumSize(new Dimension(270, 95));
        for (int i = 0; i < pieces.length; i++) {
            final int id = i; pieces[i] = Theme.button("piece" + i, "Piece " + (i + 1));
            pieces[i].addActionListener(e -> actions.selectPiece(currentPlayerId, id)); pieceGrid.add(pieces[i]);
        }
        side.add(Box.createVerticalStrut(6)); side.add(pieceGrid); side.add(Box.createVerticalStrut(12));
        status.setEditable(false); status.setLineWrap(true); status.setWrapStyleWord(true); status.setName("gameStatus");
        status.setFont(new Font("Segoe UI", Font.PLAIN, 14)); status.setForeground(Theme.INK); status.setOpaque(false);
        JScrollPane messages = new JScrollPane(status); messages.setBorder(null); messages.setMaximumSize(new Dimension(280, 120)); side.add(messages);
        JScrollPane sideScroll = new JScrollPane(side); sideScroll.setBorder(null); sideScroll.setPreferredSize(new Dimension(320, 600)); sideScroll.getVerticalScrollBar().setUnitIncrement(15); add(sideScroll, BorderLayout.EAST);
        JLabel footer = Theme.label("# Start   |   ★ Protection   |   Colored arrows and home paths   |   Gold ring: eligible piece", 12, false);
        add(footer, BorderLayout.SOUTH);
    }
    private int currentPlayerId;
    public void display(GameSnapshot snapshot) {
        title.setText(switch(snapshot.board().gridSize()){case 15->"EASY";case 17->"MEDIUM";default->"HARD";});
        currentPlayerId = snapshot.currentPlayer();
        GameSnapshot.PlayerView active = snapshot.players().get(currentPlayerId);
        current.setText(active.name() + " / " + active.color().label()); current.setToolTipText(active.name()); current.setForeground(new Color(active.color().rgb()));
        for (int i = 0; i < players.length; i++) {
            players[i].setVisible(i < snapshot.players().size());
            if (i < snapshot.players().size()) {
                var player = snapshot.players().get(i); long out = player.pieces().stream().filter(p -> !p.inCastle()).count();
                players[i].setText((i == currentPlayerId ? " > " : "   ") + player.name() + " - " + out + "/4 out of castle");
                players[i].setToolTipText(player.name() + " (" + player.color().label() + ")");
            }
        }
        die.setText(snapshot.lastRoll() == 0 ? "-" : Integer.toString(snapshot.lastRoll()));
        last.setText(snapshot.lastRollPlayer() < 0 ? "No roll yet" : "Last roll by " + snapshot.players().get(snapshot.lastRollPlayer()).name());
        roll.setEnabled(snapshot.phase() == TurnPhase.READY_TO_ROLL);
        phase.setText(switch (snapshot.phase()) {
            case READY_TO_ROLL -> "Ready to roll";
            case AWAITING_SELECTION -> "Choose a highlighted piece";
            case FINISHED -> "Match complete";
        });
        for (int i = 0; i < pieces.length; i++) {
            pieces[i].setEnabled(snapshot.phase() == TurnPhase.AWAITING_SELECTION && snapshot.availablePieces().contains(i));
            pieces[i].setToolTipText(active.name() + ", piece " + (i + 1) + (active.pieces().get(i).inCastle() ? " in castle" : " on route"));
        }
        status.setText(snapshot.message()); status.setCaretPosition(0); updateClock(snapshot.elapsedSeconds()); board.display(snapshot);
    }
    public void updateClock(long seconds) { clock.setText(GameClock.format(seconds)); }
}
