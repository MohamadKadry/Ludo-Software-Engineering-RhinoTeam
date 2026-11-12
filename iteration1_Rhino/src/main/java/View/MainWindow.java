package View;

import Model.GameSnapshot;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class MainWindow extends JFrame {
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final SetupPanel setup;
    private final GamePanel game;
    private final Timer timer;
    public MainWindow(GameActions actions) {
        super("Rhino - Educational Ludo - Iteration 1"); setName("rhinoWindow");
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout()); setContentPane(root);
        JPanel header = new JPanel(new BorderLayout()); header.setBackground(Theme.INK); header.setBorder(new EmptyBorder(12, 22, 12, 22));
        JLabel brand = Theme.label("RHINO  /  Educational Ludo", 20, true); brand.setForeground(Color.WHITE); header.add(brand, BorderLayout.WEST);
        JLabel local = Theme.label("Local play  |  2-4 players", 13, false); local.setForeground(new Color(215, 222, 240)); header.add(local, BorderLayout.EAST); root.add(header, BorderLayout.NORTH);
        setup = new SetupPanel(actions); game = new GamePanel(actions);
        content.add(home(actions), "home"); content.add(setup, "setup"); content.add(game, "game"); root.add(content, BorderLayout.CENTER);
        JTextArea scope = new JTextArea("Iteration 1: Easy setup, shared-route movement and turns. Home movement, finishing, capture, blocks and questions are planned for later iterations.");
        scope.setEditable(false); scope.setLineWrap(true); scope.setWrapStyleWord(true); scope.setBackground(new Color(231, 234, 246)); scope.setForeground(Theme.INK);
        scope.setFont(new Font("Segoe UI", Font.PLAIN, 12)); scope.setBorder(new EmptyBorder(8, 18, 8, 18)); scope.setRows(2); root.add(scope, BorderLayout.SOUTH);
        timer = new Timer(1000, e -> actions.refreshClock());
        Rectangle bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1140, bounds.width - 20), Math.min(820, bounds.height - 20));
        setMinimumSize(new Dimension(Math.min(900, bounds.width - 20), Math.min(640, bounds.height - 20))); setLocationRelativeTo(null);
        addWindowListener(new java.awt.event.WindowAdapter() { @Override public void windowClosed(java.awt.event.WindowEvent e) { timer.stop(); } });
    }
    private JPanel home(GameActions actions) {
        JPanel panel = new JPanel(new GridBagLayout()); panel.setBackground(Theme.BACKGROUND);
        JPanel body = Theme.column(); body.add(Theme.label("Your next move starts here", 30, true)); body.add(Box.createVerticalStrut(10));
        body.add(Theme.label("A shared-screen Ludo project by Team Rhino", 16, false)); body.add(Box.createVerticalStrut(24));
        JButton start = Theme.button("newGame", "New game"); start.addActionListener(e -> actions.newGame()); body.add(start); body.add(Box.createVerticalStrut(12));
        JButton history = Theme.button("history", "Game history - Iteration 3"); history.setEnabled(false); history.setToolTipText("History is outside the approved Iteration 1 scope."); body.add(history); body.add(Box.createVerticalStrut(12));
        JButton questions = Theme.button("questionManagement", "Question management - Iteration 3"); questions.setEnabled(false); body.add(questions);
        panel.add(body); return panel;
    }
    public void showHome() { timer.stop(); cards.show(content, "home"); }
    public void showSetup() { timer.stop(); setup.clearError(); cards.show(content, "setup"); }
    public void showSetupError(String message) { setup.showError(message); }
    public void showGame(GameSnapshot snapshot) { game.display(snapshot); cards.show(content, "game"); timer.start(); }
    public void display(GameSnapshot snapshot) { game.display(snapshot); }
    public void updateClock(long seconds) { game.updateClock(seconds); }
    public boolean confirmNewGame() {
        return JOptionPane.showConfirmDialog(this, "Leave this game and start a new setup? Current progress is not saved in Iteration 1.",
            "Start a new game", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }
}
