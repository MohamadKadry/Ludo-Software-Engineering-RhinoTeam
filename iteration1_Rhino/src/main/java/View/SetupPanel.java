package View;

import Model.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public final class SetupPanel extends JPanel {
    private final JComboBox<Integer> count = new JComboBox<>(new Integer[]{2, 3, 4});
    private final List<JTextField> names = new ArrayList<>();
    private final List<JComboBox<PlayerColor>> colors = new ArrayList<>();
    private final JComboBox<Difficulty> difficulty = new JComboBox<>(Difficulty.values());
    private final JLabel error = Theme.label(" ", 14, false);
    public SetupPanel(GameActions actions) {
        super(new BorderLayout(12, 12)); setBackground(Theme.BACKGROUND); setBorder(new EmptyBorder(22, 35, 22, 35));
        JPanel intro = new JPanel(new GridLayout(0, 1, 0, 5)); intro.setOpaque(false);
        intro.add(Theme.label("Set up your match", 28, true));
        intro.add(Theme.label("Enter 2-4 players in turn order. Choose a different color for each player.", 15, false));
        add(intro, BorderLayout.NORTH);
        JPanel form = Theme.column();
        JPanel countRow = new JPanel(new FlowLayout(FlowLayout.LEFT)); countRow.setOpaque(false);
        count.setName("playerCount"); count.getAccessibleContext().setAccessibleName("Number of players");
        countRow.add(Theme.label("Players", 16, true)); countRow.add(count); form.add(countRow);
        JPanel players = new JPanel(new GridLayout(4, 3, 12, 18)); players.setOpaque(false);
        for (int i = 0; i < 4; i++) {
            players.add(Theme.label("Player " + (i + 1), 15, true));
            JTextField field = new JTextField("Player " + (i + 1), 16); field.setName("playerName" + i);
            field.setFont(new Font("Segoe UI", Font.PLAIN, 16)); field.getAccessibleContext().setAccessibleName("Player " + (i + 1) + " name");
            names.add(field); players.add(field);
            JComboBox<PlayerColor> color = new JComboBox<>(PlayerColor.values()); color.setSelectedIndex(i);
            color.setName("playerColor" + i); color.getAccessibleContext().setAccessibleName("Player " + (i + 1) + " color");
            colors.add(color); players.add(color);
        }
        players.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260)); form.add(players);
        form.add(Box.createVerticalStrut(16));
        JPanel level = new JPanel(new FlowLayout(FlowLayout.LEFT)); level.setOpaque(false);
        difficulty.setName("difficulty"); difficulty.getAccessibleContext().setAccessibleName("Difficulty");
        level.add(Theme.label("Difficulty", 15, true)); level.add(difficulty); form.add(level);
form.add(Theme.label("Choose Easy, Medium or Hard to start your game.", 13, false));
        form.add(Box.createVerticalStrut(12)); error.setForeground(new Color(170, 36, 59)); error.setName("setupError"); form.add(error);
        JPanel container = new JPanel(new BorderLayout()); container.setOpaque(false); container.add(form, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(container); scroll.setBorder(null); scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT)); buttons.setOpaque(false);
        JButton back = Theme.button("setupBack", "Main menu"); back.addActionListener(e -> actions.mainMenu()); buttons.add(back);
       JButton start = Theme.button(
    "startGame",
    "Create " + difficulty.getSelectedItem() + " game"
);

start.setMnemonic('S');

difficulty.addActionListener(e -> {
    start.setText(
        "Create " + difficulty.getSelectedItem() + " game"
    );
    clearError();
});

start.addActionListener(e -> {
    clearError();

    Difficulty selectedDifficulty =
        (Difficulty) difficulty.getSelectedItem();

    actions.startGame(
        specifications(),
        selectedDifficulty
    );
});

buttons.add(start);
        add(buttons, BorderLayout.SOUTH); count.addActionListener(e -> updateEnabledRows()); updateEnabledRows();
    }
    private void updateEnabledRows() {
        int n = (Integer) count.getSelectedItem();
        for (int i = 0; i < 4; i++) { names.get(i).setEnabled(i < n); colors.get(i).setEnabled(i < n); }
        error.setText(" ");
    }
    public List<PlayerSpec> specifications() {
        List<PlayerSpec> result = new ArrayList<>();
        for (int i = 0; i < (Integer) count.getSelectedItem(); i++)
            result.add(new PlayerSpec(names.get(i).getText(), (PlayerColor) colors.get(i).getSelectedItem()));
        return result;
    }
    public void showError(String message) { error.setText(message); error.setToolTipText(message); }
    public void clearError() { error.setText(" "); }
}
