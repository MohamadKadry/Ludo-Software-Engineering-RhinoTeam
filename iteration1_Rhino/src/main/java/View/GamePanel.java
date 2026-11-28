package View;

import Model.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class GamePanel extends JPanel {
    private final BoardPanel board;
    private final GameStatePublisher publisher =
        new GameStatePublisher();
    private final JLabel title = Theme.label("Ludo", 20, true);
    private final JLabel clock = Theme.label("00:00:00", 18, true);
    private final JLabel current = Theme.label("", 22, true), die = Theme.label("-", 44, true);
    private final JLabel boostDie = Theme.label("-", 44, true);
private final JLabel boostLast = Theme.label("No boost roll yet", 13, false);
    private final JLabel last = Theme.label("No roll yet", 13, false), phase = Theme.label("", 14, true);
    private final JLabel[] players = new JLabel[4];
    private final JProgressBar[] finishingProgress =
        new JProgressBar[4];
    private final JTextArea rankingArea = new JTextArea(5, 20);

private final JLabel rankingTitle =
        Theme.label("PLAYER RANKING", 14, true);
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
        JPanel side = Theme.column(); 
        side.add(Theme.label("CURRENT PLAYER", 12, true)); current.setName("currentPlayer"); side.add(current); side.add(Box.createVerticalStrut(10));
side.add(Theme.label("FINISHING PROGRESS", 14, true));

for (int i = 0; i < players.length; i++) {

    players[i] = Theme.label("", 14, false);
    side.add(players[i]);

    finishingProgress[i] = new JProgressBar(0, 4);

    finishingProgress[i].setValue(0);
    finishingProgress[i].setStringPainted(true);
    finishingProgress[i].setString("0/4 finished");

    finishingProgress[i].setMaximumSize(
        new Dimension(280, 22)
    );

    side.add(finishingProgress[i]);
    side.add(Box.createVerticalStrut(8));
}       JPanel controls = Theme.column();
controls.add(Box.createVerticalStrut(10));

JPanel dicePanel = new JPanel(new GridLayout(1, 2, 10, 0));
dicePanel.setOpaque(false);

// Standard Die
JPanel standardPanel = Theme.column();
standardPanel.add(Theme.label("STANDARD DIE", 12, true));

die.setName("dieResult");
standardPanel.add(die);

// Boost Die
JPanel boostPanel = Theme.column();
boostPanel.add(Theme.label("BOOST DIE", 12, true));

boostDie.setName("boostDieResult");
boostDie.setForeground(new Color(190, 125, 20));

boostPanel.add(boostDie);
boostPanel.add(boostLast);

// Display both dice
dicePanel.add(standardPanel);
dicePanel.add(boostPanel);

dicePanel.setMaximumSize(new Dimension(300, 150));

controls.add(dicePanel);
controls.add(last);
roll.setMnemonic('R');
roll.addActionListener(e -> actions.roll());

controls.add(Box.createVerticalStrut(8));
controls.add(roll);

controls.add(Box.createVerticalStrut(10));
controls.add(phase);
controls.add(
    Theme.label("Choose one of your pieces", 13, false)
);

        JPanel pieceGrid = new JPanel(new GridLayout(2, 2, 6, 6)); pieceGrid.setOpaque(false); pieceGrid.setMaximumSize(new Dimension(270, 95));
        for (int i = 0; i < pieces.length; i++) {
            final int id = i; pieces[i] = Theme.button("piece" + i, "Piece " + (i + 1));
            pieces[i].addActionListener(e -> actions.selectPiece(currentPlayerId, id)); pieceGrid.add(pieces[i]);
        }
        
controls.add(Box.createVerticalStrut(6));
controls.add(pieceGrid);
controls.add(Box.createVerticalStrut(12));         
        status.setEditable(false); status.setLineWrap(true); status.setWrapStyleWord(true); status.setName("gameStatus");
        status.setFont(new Font("Segoe UI", Font.PLAIN, 14)); status.setForeground(Theme.INK); status.setOpaque(false);
        JScrollPane messages = new JScrollPane(status); messages.setBorder(null); messages.setMaximumSize(new Dimension(280, 120)); side.add(messages); 
        side.add(Box.createVerticalStrut(12));
side.add(rankingTitle);

rankingArea.setName("playerRanking");
rankingArea.setEditable(false);
rankingArea.setOpaque(false);
rankingArea.setLineWrap(true);
rankingArea.setWrapStyleWord(true);

rankingArea.setFont(
    new Font("Segoe UI", Font.PLAIN, 14)
);

rankingArea.setForeground(Theme.INK);
rankingArea.setText("No ranked players yet");

side.add(rankingArea);

        
JScrollPane sideScroll = new JScrollPane(side);
sideScroll.setBorder(null);
sideScroll.getVerticalScrollBar().setUnitIncrement(15);

JPanel rightPanel = new JPanel(new BorderLayout(0, 8));
rightPanel.setOpaque(false);
rightPanel.setPreferredSize(new Dimension(320, 600));

rightPanel.add(sideScroll, BorderLayout.CENTER);
rightPanel.add(controls, BorderLayout.SOUTH);

add(rightPanel, BorderLayout.EAST);        
        JLabel footer = Theme.label("# Start   |   ★ Protection   |   Colored arrows and home paths   |   Gold ring: eligible piece", 12, false);
        add(footer, BorderLayout.SOUTH);
        // Observer Design Pattern

publisher.addObserver(this::updateRanking);
publisher.addObserver(this::updatePlayerProgress);
    }
    private int currentPlayerId;
public void display(GameSnapshot snapshot) {

    rankingTitle.setText(
        snapshot.finished()
            ? "FINAL RANKING"
            : "PLAYER RANKING"
    );

    title.setText(switch (snapshot.board().gridSize()) {
        case 15 -> "EASY";
        case 17 -> "MEDIUM";
        default -> "HARD";
    });

    currentPlayerId = snapshot.currentPlayer();

    GameSnapshot.PlayerView active =
        snapshot.players().get(currentPlayerId);

    current.setText(
        active.name() + " / " + active.color().label()
    );

    current.setToolTipText(active.name());

    current.setForeground(
        new Color(active.color().rgb())
    );

    die.setText(
        snapshot.lastRoll() == 0
            ? "-"
            : Integer.toString(snapshot.lastRoll())
    );

    last.setText(
        snapshot.lastRollPlayer() < 0
            ? "No roll yet"
            : "Last roll by "
                + snapshot.players()
                    .get(snapshot.lastRollPlayer()).name()
    );

    roll.setEnabled(
        snapshot.phase() == TurnPhase.READY_TO_ROLL
    );

    phase.setText(switch (snapshot.phase()) {
        case READY_TO_ROLL -> "Ready to roll";
        case AWAITING_SELECTION -> "Choose a highlighted piece";
        case FINISHED -> "Match complete";
    });

    for (int i = 0; i < pieces.length; i++) {

        pieces[i].setEnabled(
            snapshot.phase() == TurnPhase.AWAITING_SELECTION
            && snapshot.availablePieces().contains(i)
        );

        pieces[i].setToolTipText(
            active.name() + ", piece " + (i + 1)
            + (active.pieces().get(i).inCastle()
                ? " in castle"
                : " on route")
        );
    }

    status.setText(snapshot.message());
    status.setCaretPosition(0);

    updateClock(snapshot.elapsedSeconds());

    // Observer Design Pattern
board.display(snapshot);

// Observer Design Pattern - T43
publisher.notifyObservers(snapshot);}
public void updateClock(long seconds) {
    clock.setText(GameClock.format(seconds));
}

public void displayBoostResult(String result) {
    boostDie.setText(result);
    boostLast.setText("Boost result");
}

public void clearBoostResult() {
    boostDie.setText("-");
    boostLast.setText("No boost roll yet");
}
private void updateRanking(GameSnapshot snapshot) {

    if (snapshot.ranking().isEmpty()) {
        rankingArea.setText("No ranked players yet");
        return;
    }

    StringBuilder result = new StringBuilder();

    int position = 1;

    for (int playerId : snapshot.ranking()) {

        for (GameSnapshot.PlayerView player : snapshot.players()) {

            if (player.id() == playerId) {

                result.append(position)
                      .append(". ")
                      .append(player.name())
                      .append("\n");

                position++;
                break;
            }
        }
    }

    rankingArea.setText(result.toString());
}
private void updatePlayerProgress(GameSnapshot snapshot) {

    for (int i = 0; i < players.length; i++) {

        boolean visible = i < snapshot.players().size();

        players[i].setVisible(visible);
        finishingProgress[i].setVisible(visible);

        if (visible) {

            var player = snapshot.players().get(i);

            int finishPosition =
                snapshot.board().finishProgress(player.color());

            int finishedPieces = (int) player.pieces()
                .stream()
                .filter(piece ->
                    piece.progress() == finishPosition)
                .count();

            players[i].setText(
                (i == snapshot.currentPlayer() ? " > " : "   ")
                + player.name()
            );

            players[i].setToolTipText(
                player.name() + " (" 
                + player.color().label() + ")"
            );

            finishingProgress[i].setValue(finishedPieces);

            finishingProgress[i].setString(
                finishedPieces + "/4 finished"
            );

            finishingProgress[i].setForeground(
                new Color(player.color().rgb())
            );
        }
    }
}
}
