package View;

import Model.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** New game setup: seats with names and colours, and the difficulty. Validation stays in the Model. */
public final class SetupPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final PlayerColor[] COLORS = PlayerColor.values();

    private final JComboBox<Integer> count = new JComboBox<>(new Integer[]{2, 3, 4});
    private final List<JTextField> names = new ArrayList<>();
    private final List<Theme.Card> seats = new ArrayList<>();
    private final List<JLabel> seatErrors = new ArrayList<>();
    private final List<List<Swatch>> swatches = new ArrayList<>();
    private final PlayerColor[] chosen = new PlayerColor[4];
    private final List<JButton> levels = new ArrayList<>();
    private Difficulty difficulty = Difficulty.EASY;
    private final JLabel error = Theme.label(" ", 14f, Fonts.Weight.MEDIUM, Theme.ERROR);
    private final JLabel summary = Theme.label(" ", 14f, Fonts.Weight.REGULAR, Theme.MUTED);

    public SetupPanel(GameActions actions) {
        super(new BorderLayout()); setBackground(Theme.TABLE);

        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.LINE_SOFT), new EmptyBorder(14, 28, 14, 28)));
        header.add(MainWindow.brand(13f, 20), BorderLayout.WEST);
        header.add(Theme.label("New game", 14f, Fonts.Weight.REGULAR, Theme.MUTED), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel main = new JPanel(new GridBagLayout()); main.setOpaque(false);
        main.setBorder(new EmptyBorder(20, 28, 8, 28));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0; c.fill = GridBagConstraints.BOTH; c.anchor = GridBagConstraints.NORTH; c.weighty = 1;
        c.gridx = 0; c.weightx = 7; c.insets = new Insets(0, 0, 0, 28); main.add(playersColumn(), c);
        c.gridx = 1; c.weightx = 5; c.insets = new Insets(0, 0, 0, 0); main.add(difficultyColumn(), c);
        add(main, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(16, 0)); footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE_SOFT), new EmptyBorder(14, 28, 14, 28)));
        JButton back = Theme.button("setupBack", "Main menu", Theme.Kind.GHOST); back.addActionListener(e -> actions.mainMenu());
        footer.add(back, BorderLayout.WEST);
        error.setName("setupError"); error.setHorizontalAlignment(SwingConstants.LEFT);
        footer.add(error, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0)); right.setOpaque(false);
        right.add(summary);
        JButton start = Theme.button("startGame", "Start game", Theme.Kind.PRIMARY); start.setMnemonic('S');
        start.setPreferredSize(new Dimension(150, 44));
        start.addActionListener(e -> actions.startGame(specifications(), difficulty));
        right.add(start);
        footer.add(right, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        count.addActionListener(e -> updateEnabledRows());
        updateEnabledRows();
    }

    private JComponent playersColumn() {
        JPanel col = Theme.column();
        JPanel top = new JPanel(new BorderLayout()); top.setOpaque(false);
        top.add(Theme.label("Who is playing?", 26f, Fonts.Weight.BOLD, Theme.TEXT), BorderLayout.WEST);
        JPanel countRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); countRow.setOpaque(false);
        JLabel countLabel = Theme.label("Players", 14f, Fonts.Weight.MEDIUM, Theme.MUTED);
        count.setName("playerCount"); count.getAccessibleContext().setAccessibleName("Number of players");
        Theme.style(count); count.setPreferredSize(new Dimension(76, 38));
        countLabel.setLabelFor(count);
        countRow.add(countLabel); countRow.add(count);
        top.add(countRow, BorderLayout.EAST);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        col.add(top);
        col.add(Box.createVerticalStrut(4));
        col.add(Theme.label("Turns follow seat order. Seat 1 starts.", 13.5f, Fonts.Weight.REGULAR, Theme.MUTED));
        col.add(Box.createVerticalStrut(12));
        for (int i = 0; i < 4; i++) { col.add(seat(i)); col.add(Box.createVerticalStrut(8)); }
        return col;
    }

    private JComponent seat(int i) {
        chosen[i] = COLORS[i];
        Theme.Card card = new Theme.Card(new GridBagLayout(), Theme.PANEL, null, 10, 14);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0; c.anchor = GridBagConstraints.WEST;
        JLabel number = Theme.label(Integer.toString(i + 1), 15f, Fonts.Weight.SEMIBOLD, Theme.MUTED);
        number.setPreferredSize(new Dimension(22, 20));
        c.gridx = 0; c.insets = new Insets(0, 0, 0, 10); card.add(number, c);

        JTextField field = Theme.textField("playerName" + i, "Player " + (i + 1));
        field.getAccessibleContext().setAccessibleName("Player " + (i + 1) + " name");
        field.setPreferredSize(new Dimension(180, 42));
        number.setLabelFor(field);
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { nameChanged(i); }
            public void removeUpdate(DocumentEvent e) { nameChanged(i); }
            public void changedUpdate(DocumentEvent e) { nameChanged(i); }
        });
        names.add(field);
        c.gridx = 1; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.insets = new Insets(0, 0, 0, 14); card.add(field, c);

        JPanel group = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); group.setOpaque(false);
        group.getAccessibleContext().setAccessibleName("Player " + (i + 1) + " colour");
        List<Swatch> row = new ArrayList<>();
        for (PlayerColor color : COLORS) {
            Swatch s = new Swatch(color, i);
            s.addActionListener(e -> { chosen[i] = color; refreshSwatches(); });
            row.add(s); group.add(s);
        }
        swatches.add(row);
        c.gridx = 2; c.weightx = 0; c.fill = GridBagConstraints.NONE; c.insets = new Insets(0, 0, 0, 0); card.add(group, c);

        JLabel seatError = Theme.label(" ", 12.5f, Fonts.Weight.REGULAR, Theme.ERROR);
        seatError.setVisible(false);
        c.gridy = 1; c.gridx = 1; c.gridwidth = 2; c.insets = new Insets(4, 0, 0, 0); card.add(seatError, c);
        seatErrors.add(seatError);
        seats.add(card);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        return card;
    }

    private JComponent difficultyColumn() {
        JPanel col = Theme.column();
        col.add(Theme.label("Difficulty", 26f, Fonts.Weight.BOLD, Theme.TEXT));
        col.add(Box.createVerticalStrut(18));
        String[][] info = {
            {"Easy", "Standard die · 52-square track"},
            {"Medium", "Adds the Boost die and question squares"},
            {"Hard", "Adds the UltraBoost die and larger tracks"}};
        Difficulty[] values = {Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD};
        for (int k = 0; k < 3; k++) {
            Difficulty d = values[k];
            boolean available = d == Difficulty.EASY;
            JButton tile = Theme.button("difficulty" + info[k][0], "", Theme.Kind.SECONDARY);
            tile.setLayout(new BorderLayout()); tile.setBorder(new EmptyBorder(10, 16, 10, 16));
            JPanel text = Theme.column();
            JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
            head.add(Theme.label(info[k][0], 17f, Fonts.Weight.SEMIBOLD, available ? Theme.TEXT : Theme.DISABLED), BorderLayout.WEST);
            if (!available) head.add(Theme.label("Not available yet", 12f, Fonts.Weight.MEDIUM, Theme.FAINT), BorderLayout.EAST);
            text.add(head);
            text.add(Box.createVerticalStrut(4));
            text.add(Theme.label(info[k][1], 13.5f, Fonts.Weight.REGULAR, available ? Theme.MUTED : Theme.DISABLED));
            tile.add(text, BorderLayout.CENTER);
            tile.getAccessibleContext().setAccessibleName(info[k][0] + " difficulty" + (available ? "" : ", not available yet"));
            tile.setEnabled(available);
            tile.addActionListener(e -> { difficulty = d; refreshLevels(); });
            Dimension size = new Dimension(Integer.MAX_VALUE, 72);
            tile.setMaximumSize(size); tile.setPreferredSize(new Dimension(300, 72));
            levels.add(tile);
            col.add(tile); col.add(Box.createVerticalStrut(10));
        }
        refreshLevels();
        return col;
    }

    private void refreshLevels() {
        Difficulty[] values = {Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD};
        for (int k = 0; k < levels.size(); k++) {
            levels.get(k).putClientProperty("rhino.selected", values[k] == difficulty);
            levels.get(k).repaint();
        }
        updateSummary();
    }

    private void nameChanged(int i) {
        // Called while the document is notifying listeners: changing orientation now would modify
        // the document again, which Swing forbids. Apply it once the edit has finished.
        SwingUtilities.invokeLater(() -> {
            JTextField field = names.get(i);
            String text = field.getText();
            ComponentOrientation wanted = Bidi.startsRightToLeft(text) ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT;
            if (!wanted.equals(field.getComponentOrientation())) field.setComponentOrientation(wanted);
            field.setFont(Fonts.forText(text, Fonts.Weight.MEDIUM, 16f));
            markSeat(i, null);
        });
    }

    private void updateEnabledRows() {
        int n = (Integer) count.getSelectedItem();
        for (int i = 0; i < 4; i++) {
            boolean on = i < n;
            names.get(i).setEnabled(on);
            for (Swatch s : swatches.get(i)) s.setEnabled(on);
            seats.get(i).setVisible(true);
            markSeat(i, null);
        }
        for (int i = 0; i < 4; i++) if (i < n && !isFree(chosen[i], i)) chosen[i] = firstFree(i);
        refreshSwatches();
        error.setText(" ");
        updateSummary();
    }

    private boolean isFree(PlayerColor color, int seat) {
        int n = (Integer) count.getSelectedItem();
        for (int j = 0; j < n; j++) if (j != seat && chosen[j] == color) return false;
        return true;
    }
    private PlayerColor firstFree(int seat) { for (PlayerColor c : COLORS) if (isFree(c, seat)) return c; return chosen[seat]; }

    private void refreshSwatches() {
        int n = (Integer) count.getSelectedItem();
        for (int i = 0; i < 4; i++)
            for (Swatch s : swatches.get(i)) {
                boolean active = i < n;
                s.taken = active && !isFree(s.color, i);
                s.selected = chosen[i] == s.color;
                s.setEnabled(active && !s.taken);
                s.getAccessibleContext().setAccessibleName(s.color.label() + (s.selected ? ", selected" : s.taken ? ", taken" : ""));
                s.repaint();
            }
    }

    private void updateSummary() {
        String level = difficulty == Difficulty.EASY ? "Easy" : difficulty == Difficulty.MEDIUM ? "Medium" : "Hard";
        summary.setText(count.getSelectedItem() + " players · " + level);
    }

    private void markSeat(int i, String message) {
        boolean bad = message != null;
        ((Theme.FieldBorder) names.get(i).getBorder()).invalid = bad;
        names.get(i).repaint();
        seats.get(i).setOutline(bad ? Theme.ERROR_LINE : null);
        seatErrors.get(i).setText(bad ? message : " ");
        seatErrors.get(i).setVisible(bad);
        revalidate();
    }

    public List<PlayerSpec> specifications() {
        List<PlayerSpec> result = new ArrayList<>();
        for (int i = 0; i < (Integer) count.getSelectedItem(); i++)
            result.add(new PlayerSpec(names.get(i).getText(), chosen[i]));
        return result;
    }

    private static final Pattern PLAYER = Pattern.compile("Player (\\d)");

    public void showError(String message) {
        Theme.setText(error, message, Fonts.Weight.MEDIUM, 14f);
        error.setToolTipText(message);
        Matcher m = PLAYER.matcher(message == null ? "" : message);
        if (m.find()) {
            int seat = Integer.parseInt(m.group(1)) - 1;
            if (seat >= 0 && seat < 4) { markSeat(seat, message); names.get(seat).requestFocusInWindow(); }
        }
    }

    public void clearError() {
        error.setText(" ");
        for (int i = 0; i < 4; i++) markSeat(i, null);
    }

    /** One round colour choice; taken colours are faded and cannot be chosen. */
    private static final class Swatch extends JButton {
        private static final long serialVersionUID = 1L;
        final PlayerColor color;
        boolean selected, taken;
        Swatch(PlayerColor color, int seat) {
            this.color = color;
            setName("playerColor" + seat + "_" + color.name());
            setPreferredSize(new Dimension(36, 36));
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(color.label());
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float s = Math.min(getWidth(), getHeight());
            if (selected && isEnabled()) {
                g.setColor(Theme.TEXT); g.fill(new Ellipse2D.Float(0, 0, s, s));
                g.setColor(Theme.PANEL); g.fill(new Ellipse2D.Float(3, 3, s - 6, s - 6));
            }
            Color fill = Theme.piece(color);
            if (!isEnabled()) fill = new Color(fill.getRed(), fill.getGreen(), fill.getBlue(), taken ? 60 : 40);
            g.setColor(fill); g.fill(new Ellipse2D.Float(5, 5, s - 10, s - 10));
            if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new Ellipse2D.Float(1, 1, s - 2, s - 2)); }
            g.dispose();
        }
    }
}
