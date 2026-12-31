package View;

import Model.*;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * New game setup, "Tabletop Arena": four seat stations around a tilted preview of the chosen board,
 * on the same felt table as the game. Each seat has a crowned soldier, a name and a colour; a colour
 * belongs to one seat only. Validation stays in the Model; this screen only collects the choices.
 *
 * <p>Component names used by the controller and tests are unchanged: playerCount, playerName0-3,
 * playerColor{seat}_{COLOR}, difficultyEasy/Medium/Hard, setupBack, setupError, startGame.
 * The fourth token, difficultyCustom, opens "Your own rules" (see {@link CustomGamePanel}); editCustomRules opens it again.
 */
public final class SetupPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final PlayerColor[] COLORS = PlayerColor.values();
    private static final Difficulty[] LEVELS = {Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD};

    private final JComboBox<Integer> count = new JComboBox<>(new Integer[]{2, 3, 4});
    private final List<JTextField> names = new ArrayList<>();
    private final List<Station> stations = new ArrayList<>();
    private final List<JLabel> seatErrors = new ArrayList<>();
    private final List<JButton> takeSeat = new ArrayList<>();
    private final List<List<Swatch>> swatches = new ArrayList<>();
    private final List<JLabel> colourNames = new ArrayList<>();
    private final PlayerColor[] chosen = new PlayerColor[4];
    private final List<LevelToken> levels = new ArrayList<>();
    private Difficulty difficulty = Difficulty.EASY;
    private final JCheckBox shields = new JCheckBox("Capture shields");
    private final JCheckBox computer = new JCheckBox("Play vs computer");
    private final String[] humanNames = new String[4];
    private boolean computerMode;
    private final JCheckBox timed = new JCheckBox("Question timer", true);
    /** True when the Custom token is chosen; then {@link #customRules} are played. */
    private boolean custom;
    private GameSettings customRules;   // null until the players have chosen their own rules once
    private Runnable openCustom = () -> { };
    private final PillButton editCustom = new PillButton("editCustomRules", "Edit rules", false) {
        private static final long serialVersionUID = 1L;
        @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); return new Dimension(d.width - 6, 26); }
        @Override public Dimension getMinimumSize() { return getPreferredSize(); }
    };
    private int seatedBefore = 0;   // how many seats were playing before the count last changed
    private final JLabel error = Theme.label(" ", 14f, Fonts.Weight.MEDIUM, Theme.ERROR);
    private final JLabel seated = Theme.label(" ", 14f, Fonts.Weight.REGULAR, Theme.SAND_LIGHT);
    private final JLabel levelTag = Theme.label(" ", 12f, Fonts.Weight.SEMIBOLD, Theme.SAND);
    private final JLabel levelLine = Theme.label(" ", 14.5f, Fonts.Weight.REGULAR, Theme.SOFT_TEXT);
    private final BoardPreview preview = new BoardPreview();

    public SetupPanel(GameActions actions) {
        super(new BorderLayout());
        setOpaque(false);
        for (int i = 0; i < 4; i++) chosen[i] = COLORS[i];

        // Header: brand, title, back
        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        header.setBorder(new EmptyBorder(14, 32, 6, 32));
        header.add(MainWindow.brand(12f, 18), BorderLayout.WEST);
        JLabel title = Theme.label("NEW GAME  ·  SEAT THE TABLE", 12.5f, Fonts.Weight.MEDIUM, Theme.SAND);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title, BorderLayout.CENTER);
        JButton back = new PillButton("setupBack", "Main menu", false);
        back.addActionListener(e -> actions.mainMenu());
        header.add(ThemeSwitch.withToggle(back), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Stations left and right, the board and difficulty in the middle
        for (int i = 0; i < 4; i++) stations.add(station(i));
        JPanel main = new JPanel(new GridBagLayout()); main.setOpaque(false);
        main.setBorder(new EmptyBorder(4, 28, 0, 28));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0; c.fill = GridBagConstraints.BOTH; c.weighty = 1;
        c.gridx = 0; c.weightx = 0; c.insets = new Insets(0, 0, 0, 18); main.add(column(stations.get(0), stations.get(3)), c);
        c.gridx = 1; c.weightx = 1; c.insets = new Insets(0, 0, 0, 0); main.add(centre(), c);
        c.gridx = 2; c.weightx = 0; c.insets = new Insets(0, 18, 0, 0); main.add(column(stations.get(1), stations.get(2)), c);
        add(main, BorderLayout.CENTER);

        // Footer: how many seats, any error, start
        JPanel footer = new JPanel(new BorderLayout(16, 0)); footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(10, 32, 18, 32));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); left.setOpaque(false);
        JLabel countLabel = Theme.label("Players", 14f, Fonts.Weight.MEDIUM, Theme.SAND);
        count.setName("playerCount"); count.getAccessibleContext().setAccessibleName("Number of players");
        // The combo keeps the selection (and its name for tests); the visible control is a 2-3-4 segment.
        count.setVisible(false);
        CountPicker picker = new CountPicker();
        countLabel.setLabelFor(picker.buttons[0]);
        left.add(countLabel); left.add(picker); left.add(count); left.add(seated);
        footer.add(left, BorderLayout.WEST);
        error.setName("setupError"); error.setHorizontalAlignment(SwingConstants.CENTER);
        footer.add(error, BorderLayout.CENTER);
        JButton start = new PillButton("startGame", "START THE GAME", true);
        start.setMnemonic('S');
        start.addActionListener(e -> {
            if (custom && customRules != null) actions.startGame(specifications(), customRules);
            else actions.startGame(specifications(), GameSettings.preset(difficulty, timed.isSelected()));
        });
        footer.add(start, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        count.addActionListener(e -> { updateEnabledRows(); picker.sync(); });
        updateEnabledRows();
        refreshLevels();
    }

    // ------------------------------------------------------------------ layout pieces

    private static JComponent column(JComponent top, JComponent bottom) {
        JPanel col = new JPanel(new GridBagLayout()); col.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.fill = GridBagConstraints.HORIZONTAL; c.weightx = 1;
        c.gridy = 0; c.anchor = GridBagConstraints.NORTH; c.weighty = 1; col.add(top, c);
        c.gridy = 1; c.anchor = GridBagConstraints.SOUTH; c.insets = new Insets(14, 0, 0, 0); col.add(bottom, c);
        return col;
    }

    private JComponent centre() {
        JPanel col = new JPanel(new GridBagLayout()); col.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.weightx = 1; c.fill = GridBagConstraints.BOTH;
        c.gridy = 0; c.weighty = 1; col.add(preview, c);
        c.weighty = 0; c.fill = GridBagConstraints.NONE;
        levelTag.setHorizontalAlignment(SwingConstants.CENTER);
        levelLine.setHorizontalAlignment(SwingConstants.CENTER);
        JPanel tagRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0)); tagRow.setOpaque(false);
        editCustom.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 12.5f));
        editCustom.setToolTipText("Change the board, squares, timer and dice");
        editCustom.addActionListener(e -> openCustom.run());
        editCustom.setVisible(false);
        timed.setName("presetQuestionTimer");
        timed.setOpaque(false);
        timed.setForeground(Theme.SOFT_TEXT);
        timed.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13f));
        timed.setToolTipText("Uncheck to answer without a time limit.");
        computer.setName("versusComputer");
        computer.setOpaque(false);
        computer.setForeground(Theme.SOFT_TEXT);
        computer.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13f));
        computer.setToolTipText("Easy only: one human and one to three computer opponents");
        computer.addActionListener(e -> { updateComputerMode(); clearError(); });
        tagRow.add(levelTag); tagRow.add(editCustom); tagRow.add(timed); tagRow.add(computer);
        c.gridy = 1; c.insets = new Insets(2, 0, 2, 0); col.add(tagRow, c);
        // the line may be long for custom rules: it fills the width and ends in "..." (the full text is its tooltip)
        c.gridy = 2; c.insets = new Insets(0, 0, 12, 0); c.fill = GridBagConstraints.HORIZONTAL;
        col.add(levelLine, c);
        c.fill = GridBagConstraints.NONE;
        JPanel tokens = new JPanel(new GridLayout(1, 4, 10, 0)); tokens.setOpaque(false);
        tokens.getAccessibleContext().setAccessibleName("Difficulty");
        for (int k = 0; k < 3; k++) {
            Difficulty d = LEVELS[k];
            LevelToken t = new LevelToken(d, k);
            t.addActionListener(e -> { difficulty = d; custom = false; refreshLevels(); clearError(); });
            levels.add(t); tokens.add(t);
        }
        LevelToken own = new LevelToken(null, 3);   // Custom: the players choose the rules
        own.addActionListener(e -> { clearError(); openCustom.run(); });
        levels.add(own); tokens.add(own);
        c.gridy = 3; c.insets = new Insets(0, 0, 4, 0); col.add(tokens, c);
        shields.setName("captureShields");
        shields.setOpaque(false);
        shields.setForeground(Theme.SOFT_TEXT);
        shields.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13f));
        shields.setToolTipText("Optional rule: each player can prevent one capture per game.");
        c.gridy = 4;
        col.add(shields, c);
        return col;
    }

    private Station station(int i) {
        Station st = new Station(i);
        st.setLayout(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0; c.gridy = 0; c.gridheight = 2; c.insets = new Insets(0, 0, 0, 12);
        st.add(st.figure, c);
        c.gridheight = 1;

        JLabel seat = Theme.label("SEAT " + (i + 1), 11f, Fonts.Weight.SEMIBOLD, Theme.SAND);
        JLabel colourName = Theme.label(" ", 11f, Fonts.Weight.SEMIBOLD, Theme.SAND_LIGHT);
        colourNames.add(colourName);
        JPanel head = new JPanel(new BorderLayout(8, 0)); head.setOpaque(false);
        head.add(seat, BorderLayout.WEST); head.add(colourName, BorderLayout.EAST);
        c.gridx = 1; c.gridy = 0; c.weightx = 1; c.fill = GridBagConstraints.HORIZONTAL; c.insets = new Insets(0, 0, 2, 0);
        st.add(head, c);

        JPanel slot = new JPanel(new CardLayout()); slot.setOpaque(false);
        JTextField field = new JTextField("Player " + (i + 1)) {
            private static final long serialVersionUID = 1L;
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setColor(Theme.glass(!isEnabled() ? 0 : hasFocus() ? 22 : 12));
                g.fillRect(0, 0, getWidth(), getHeight());
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        field.setName("playerName" + i);
        field.setDisabledTextColor(Theme.DISABLED);
        field.setSelectionColor(new Color(0x2F6FDB)); field.setSelectedTextColor(Color.WHITE);
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { field.repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { field.repaint(); }
        });
        field.getAccessibleContext().setAccessibleName("Player " + (i + 1) + " name");
        field.setOpaque(false); field.setBackground(new Color(0, 0, 0, 0));
        field.setForeground(Theme.TEXT); field.setCaretColor(Theme.TEXT);
        field.setBorder(new Underline(i));
        field.setFont(Fonts.forText(field.getText(), Fonts.Weight.SEMIBOLD, 18f));
        field.setPreferredSize(new Dimension(140, 38)); field.setMinimumSize(new Dimension(110, 38));
        seat.setLabelFor(field);
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { nameChanged(i); }
            public void removeUpdate(DocumentEvent e) { nameChanged(i); }
            public void changedUpdate(DocumentEvent e) { nameChanged(i); }
        });
        names.add(field);
        JButton take = new PillButton("takeSeat" + i, "+ Take seat", false);
        take.getAccessibleContext().setAccessibleName("Add player " + (i + 1));
        take.addActionListener(e -> { count.setSelectedItem(i + 1); names.get(i).requestFocusInWindow(); });
        takeSeat.add(take);
        JPanel takeWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); takeWrap.setOpaque(false); takeWrap.add(take);
        slot.add(field, "on"); slot.add(takeWrap, "off");
        c.gridy = 1; st.add(slot, c);

        JLabel seatError = Theme.label(" ", 12.5f, Fonts.Weight.REGULAR, Theme.ERROR);
        seatError.setVisible(false); seatErrors.add(seatError);
        c.gridx = 0; c.gridy = 2; c.gridwidth = 2; c.insets = new Insets(8, 0, 0, 0); st.add(seatError, c);

        JPanel group = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); group.setOpaque(false);
        group.getAccessibleContext().setAccessibleName("Player " + (i + 1) + " colour");
        List<Swatch> row = new ArrayList<>();
        for (PlayerColor color : COLORS) {
            Swatch s = new Swatch(color, i);
            s.addActionListener(e -> {
                if (chosen[i] == color) return;               // already this player's colour
                int other = owner(color, i);                  // a colour another player has: the two swap
                if (other >= 0) { chosen[other] = chosen[i]; stations.get(other).flash(); }
                chosen[i] = color; refreshSwatches(); stations.get(i).flash(); preview.repaint();
                notice(other >= 0
                    ? "Colours swapped: Player " + (i + 1) + " is now " + color.label()
                        + ", Player " + (other + 1) + " is now " + chosen[other].label() + "."
                    : "Player " + (i + 1) + " is now " + color.label() + ".");
            });
            row.add(s); group.add(s);
        }
        swatches.add(row);
        c.gridy = 3; c.insets = new Insets(10, 0, 0, 0); st.add(group, c);
        st.slot = slot;
        return st;
    }

    // ------------------------------------------------------------------ state

    private void refreshLevels() {
        boolean own = custom && customRules != null;
        for (LevelToken t : levels) t.setSelectedLevel(own ? t.level == null : t.level == difficulty);
        editCustom.setVisible(own);
        timed.setVisible(!own && difficulty != Difficulty.EASY);
        boolean allowsComputer = !own && difficulty == Difficulty.EASY;
        computer.setVisible(allowsComputer);
        if (!allowsComputer) computer.setSelected(false);
        updateComputerMode();
        timed.setText("Timer (" + difficulty.questionSeconds() + " s)");
        if (own) {
            levelTag.setText("YOUR OWN RULES");
            levelLine.setText(customRules.summary());
            levelLine.setToolTipText(customRules.summary());
            preview.show(customRules);
        } else {
            int k = difficulty.ordinal();
            String[] tags = {"THE CLASSIC TABLE", "THE STRATEGIST’S BOARD", "THE GAUNTLET"};
 String[] lines = {"One ring, one die. No questions, no surprises.",
    "Two rings, Boost die. 6 questions, 2 surprises.",
    "Three rings, UltraBoost die. 9 questions, 3 surprises."};
            levelTag.setText(tags[k]); levelLine.setText(lines[k]); levelLine.setToolTipText(null);
            preview.show(GameSettings.of(difficulty));
        }
        updateSummary();
    }

    /** What the Custom token and "Edit rules" do: open "Your own rules" (set by the window). */
    void onCustomize(Runnable open) { openCustom = java.util.Objects.requireNonNull(open); }
    /** The custom rules chosen so far, or a starting point when none were chosen yet. */
    GameSettings customRules() { return customRules != null ? customRules : GameSettings.customDefault(); }
    /** Plays the given custom rules: the Custom token becomes the chosen one. */
    void useCustom(GameSettings rules) { customRules = java.util.Objects.requireNonNull(rules); custom = true; refreshLevels(); }
    /** True when the next game uses custom rules. */
    boolean customChosen() { return custom && customRules != null; }
    /** The seat (0-3) that holds a colour, or -1: lets the custom screen light the same castles. */
    int seatOf(PlayerColor color) {
        int n = (Integer) count.getSelectedItem();
        for (int j = 0; j < n; j++) if (chosen[j] == color) return j;
        return -1;
    }

    private void nameChanged(int i) {
        // Called while the document is notifying listeners: changing orientation now would modify
        // the document again, which Swing forbids. Apply it once the edit has finished.
        SwingUtilities.invokeLater(() -> {
            JTextField field = names.get(i);
            String text = field.getText();
            ComponentOrientation wanted = Bidi.startsRightToLeft(text) ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT;
            if (!wanted.equals(field.getComponentOrientation())) field.setComponentOrientation(wanted);
            field.setFont(Fonts.forText(text, Fonts.Weight.SEMIBOLD, 18f));
            markSeat(i, null);
        });
    }

    private void updateComputerMode() {
        boolean on = computer.isSelected() && !custom && difficulty == Difficulty.EASY;
        if (on != computerMode) {
            for (int i = 1; i < 4; i++) {
                if (on) {
                    humanNames[i] = names.get(i).getText();
                    names.get(i).setText("Computer " + i);
                } else names.get(i).setText(humanNames[i] == null ? "Player " + (i + 1) : humanNames[i]);
            }
        }
        computerMode = on;
        for (int i = 1; i < 4; i++) names.get(i).setEditable(!on);
        updateSummary();
    }

    private void updateEnabledRows() {
        int n = (Integer) count.getSelectedItem();
        for (int i = 0; i < 4; i++) {
            boolean on = i < n;
            names.get(i).setEnabled(on);
            for (Swatch s : swatches.get(i)) s.setEnabled(on);
            ((CardLayout) stations.get(i).slot.getLayout()).show(stations.get(i).slot, on ? "on" : "off");
            takeSeat.get(i).setEnabled(!on);
            stations.get(i).active = on;
            stations.get(i).repaint();
            markSeat(i, null);
        }
        // Players who were already seated keep their colour; a newly added seat takes a free one.
        for (int i = seatedBefore; i < n; i++) if (!isFree(chosen[i], i)) chosen[i] = firstFree(i);
        for (int i = 0; i < n; i++) if (!isFree(chosen[i], i)) chosen[i] = firstFree(i);
        seatedBefore = n;
        refreshSwatches();
        error.setText(" ");
        updateSummary();
        preview.repaint();
    }

    private boolean isFree(PlayerColor color, int seat) {
        int n = (Integer) count.getSelectedItem();
        for (int j = 0; j < n; j++) if (j != seat && chosen[j] == color) return false;
        return true;
    }
    private PlayerColor firstFree(int seat) { for (PlayerColor c : COLORS) if (isFree(c, seat)) return c; return chosen[seat]; }
    private int owner(PlayerColor color, int except) {
        int n = (Integer) count.getSelectedItem();
        for (int j = 0; j < n; j++) if (j != except && chosen[j] == color) return j;
        return -1;
    }

    private void refreshSwatches() {
        int n = (Integer) count.getSelectedItem();
        for (int i = 0; i < 4; i++) {
            boolean active = i < n;
            for (Swatch s : swatches.get(i)) {
                int by = active ? owner(s.color, i) : -1;
                s.takenBy = by;
                s.selected = chosen[i] == s.color;
                s.setEnabled(active);                         // a taken colour can still be clicked to swap
                s.getAccessibleContext().setAccessibleName(s.color.label()
                    + (s.selected ? ", selected" : by >= 0 ? ", taken by player " + (by + 1) + ", click to swap" : ", available"));
                s.setToolTipText(by >= 0 && !s.selected ? s.color.label() + " – Player " + (by + 1) + " has it. Click to swap colours." : s.color.label());
                s.repaint();
            }
            colourNames.get(i).setText(active ? chosen[i].label().toUpperCase() : " ");
            stations.get(i).repaint();
        }
        preview.repaint();
    }

    private void updateSummary() {
        int n = (Integer) count.getSelectedItem();
        seated.setText(computerMode ? "1 human · " + (n - 1) + " computer" + (n > 2 ? "s" : "") : n == 4 ? "full table  ·  turns follow seat order" : "seated  ·  turns follow seat order");
        count.setToolTipText(n + " players");
    }

    private void markSeat(int i, String message) {
        boolean bad = message != null;
        ((Underline) names.get(i).getBorder()).invalid = bad;
        names.get(i).repaint();
        stations.get(i).invalid = bad;
        stations.get(i).repaint();
        seatErrors.get(i).setText(bad ? message : " ");
        seatErrors.get(i).setToolTipText(bad ? message : null);
        seatErrors.get(i).setVisible(bad);
        revalidate();
    }

    public List<PlayerSpec> specifications() {
        List<PlayerSpec> result = new ArrayList<>();
        for (int i = 0; i < (Integer) count.getSelectedItem(); i++)
            result.add(new PlayerSpec(names.get(i).getText(), chosen[i], computerMode && i > 0, shields.isSelected()));
        return result;
    }

    private static final Pattern PLAYER = Pattern.compile("Player (\\d)");

    public void showError(String message) {
        Theme.setText(error, message, Fonts.Weight.MEDIUM, 14f);
        error.setForeground(Theme.ERROR);
        error.setToolTipText(message);
        Matcher m = PLAYER.matcher(message == null ? "" : message);
        if (m.find()) {
            int seat = Integer.parseInt(m.group(1)) - 1;
            if (seat >= 0 && seat < 4) { markSeat(seat, message); names.get(seat).requestFocusInWindow(); }
        }
    }

    /** A short, neutral note in the footer (not an error), e.g. after a colour change. */
    void notice(String message) {
        Theme.setText(error, message, Fonts.Weight.MEDIUM, 14f);
        error.setForeground(Theme.SAND_LIGHT);
        error.setToolTipText(message);
    }

    public void clearError() {
        error.setText(" ");
        for (int i = 0; i < 4; i++) markSeat(i, null);
    }

    // ------------------------------------------------------------------ painting

    /** Felt table under the whole screen, lit from the centre. */
    @Override protected void paintComponent(Graphics graphics) { Theme.paintFelt(graphics, getWidth(), getHeight()); }

    static Shape plate(float x, float y, float w, float h, float small, float big) {
        Path2D p = new Path2D.Float();   // asymmetric corners: small at top-left and bottom-right
        p.moveTo(x + small, y); p.lineTo(x + w - big, y); p.quadTo(x + w, y, x + w, y + big);
        p.lineTo(x + w, y + h - small); p.quadTo(x + w, y + h, x + w - small, y + h);
        p.lineTo(x + big, y + h); p.quadTo(x, y + h, x, y + h - big);
        p.lineTo(x, y + small); p.quadTo(x, y, x + small, y); p.closePath();
        return p;
    }

    /** One seat: a soft panel with a colour bar, the soldier, name and colours. */
    private final class Station extends JPanel {
        private static final long serialVersionUID = 1L;
        final int seat;
        final JComponent figure = new Figure();
        JPanel slot;
        boolean active, invalid;
        private float flash;   // 1 right after a colour change, fading to 0
        private final Timer fade = new Timer(30, e -> { flash = Math.max(0, flash - 0.06f); repaint(); if (flash == 0) ((Timer) e.getSource()).stop(); });
        Station(int seat) {
            this.seat = seat; setOpaque(false);
            setBorder(new EmptyBorder(20, 18, 16, 18));
            getAccessibleContext().setAccessibleName("Seat " + (seat + 1));
        }
        void flash() { flash = 1; fade.restart(); }
        PlayerColor color() { return chosen[seat]; }
        @Override public Dimension getPreferredSize() { Dimension d = super.getPreferredSize(); return new Dimension(Math.max(262, d.width), d.height); }
        @Override public Dimension getMinimumSize() { return new Dimension(232, super.getPreferredSize().height); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float w = getWidth(), h = getHeight();
            for (int i = 4; i >= 1; i--) {   // soft drop shadow
                g.setColor(new Color(0, 0, 0, 14));
                g.fill(plate(-i + 2, 6 - i + i * 1.5f, w + 2 * i - 4, h, 4, 22));
            }
            Shape body = plate(0.5f, 0.5f, w - 1, h - 1, 4, 22);
            if (Theme.mode() == Theme.Mode.LIGHT) g.setColor(active ? Theme.PANEL : Theme.ROW_ALT);   // solid, so the shadow does not grey it
            else g.setPaint(new GradientPaint(0, 0, Theme.glass(active ? 18 : 9), 0, h, Theme.glass(active ? 6 : 3)));
            g.fill(body);
            g.setColor(invalid ? Theme.ERROR_LINE : Theme.trim(active ? 60 : 35));
            g.setStroke(new BasicStroke(invalid ? 1.6f : 1f)); g.draw(body);
            if (active) {
                Color c = Theme.piece(color());
                for (int i = 6; i >= 1; i--) {   // colour bar with a glow that flares on a colour change
                    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) ((10 + 40 * flash) / i)));
                    g.fill(new RoundRectangle2D.Float(20 - i * 2, -i, w - 40 + i * 4, 3 + 2 * i, 6, 6));
                }
                g.setColor(c); g.fill(new RoundRectangle2D.Float(20, 0, w - 40, 3, 3, 3));
            }
            g.dispose();
        }
        /** The seat's crowned soldier on a soft glow, or an empty dashed outline. */
        private final class Figure extends JComponent {
            private static final long serialVersionUID = 1L;
            Figure() { setPreferredSize(new Dimension(64, 78)); setMinimumSize(new Dimension(64, 78)); }
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                float w = getWidth(), h = getHeight();
                if (active) {
                    Color c = Theme.piece(color());
                    g.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2, h * 0.85f), w * 0.6f, new float[]{0f, 1f},
                        new Color[]{new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (90 + 80 * flash)), new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)}));
                    g.fill(new Ellipse2D.Float(0, h * 0.35f, w, h * 0.65f));
                    double r = h / SoldierPiece.height(1) * 0.95;
                    SoldierPiece.paint(g, color(), w / 2, h / 2 + 1, r, 0);
                } else {
                    g.setColor(Theme.trim(110));
                    g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{5f, 5f}, 0f));
                    g.draw(new RoundRectangle2D.Float(w / 2 - 22, h - 70, 44, 62, 40, 18));
                }
                g.dispose();
            }
        }
    }

    /** A colour choice: the colour's jewel; taken colours are faded and say who has them. */
    private static final class Swatch extends JButton {
        private static final long serialVersionUID = 1L;
        final PlayerColor color;
        boolean selected;
        int takenBy = -1;
        Swatch(PlayerColor color, int seat) {
            this.color = color;
            setName("playerColor" + seat + "_" + color.name());
            setPreferredSize(new Dimension(38, 38)); setMinimumSize(new Dimension(38, 38));
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setRolloverEnabled(true);   // hover effects also on macOS, where Swing buttons ignore the mouse by default
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(color.label());
            getModel().addChangeListener(e -> repaint());
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float s = Math.min(getWidth(), getHeight()) - 2;
            Color c = Theme.piece(color);
            boolean on = selected && takenBy < 0 && isEnabled();
            RoundRectangle2D.Float tile = new RoundRectangle2D.Float(1, 1, s, s, 11, 11);
            if (on) for (int i = 4; i >= 1; i--) {
                g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 28 / i));
                g.setStroke(new BasicStroke(2 + i * 2.5f)); g.draw(tile);
            }
            g.setColor(Theme.glass(on ? 30 : getModel().isRollover() && isEnabled() ? 22 : 10)); g.fill(tile);
            g.setColor(on ? c : Theme.trim(70));
            g.setStroke(new BasicStroke(on ? 2f : 1f)); g.draw(tile);
            Composite before = g.getComposite();
            if (!isEnabled() || takenBy >= 0) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, getModel().isRollover() && isEnabled() ? 0.6f : 0.32f));
            Shape jewel = SoldierPiece.jewel(color, 1 + s / 2, 1 + s / 2, s * 0.25);
            g.setColor(c); g.fill(jewel);
            g.setColor(on ? Color.WHITE : new Color(255, 255, 255, 110)); g.setStroke(new BasicStroke(1.4f)); g.draw(jewel);
            g.setComposite(before);
            if (takenBy >= 0) {
                g.setFont(Fonts.ui(Fonts.Weight.BOLD, 9.5f));
                g.setColor(Theme.SAND);
                g.drawString("P" + (takenBy + 1), s - 13, s + 0.5f);
            }
            if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new RoundRectangle2D.Float(-0.5f, -0.5f, s + 3, s + 3, 13, 13)); }
            g.dispose();
        }
    }

    /** The name line under a seat: the seat's colour, or red when the name is missing. */
    private final class Underline extends AbstractBorder {
        private static final long serialVersionUID = 1L;
        final int seat;
        boolean invalid;
        Underline(int seat) { this.seat = seat; }
        @Override public Insets getBorderInsets(Component c) { return new Insets(4, 2, 6, 2); }
        @Override public Insets getBorderInsets(Component c, Insets i) { i.set(4, 2, 6, 2); return i; }
        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
            Graphics2D g = (Graphics2D) graphics.create();
            boolean focus = c.hasFocus();
            g.setColor(invalid ? Theme.ERROR_LINE : !c.isEnabled() ? Theme.trim(60) : Theme.piece(chosen[seat]));
            g.fillRect(x, y + h - (focus ? 3 : 2), w, focus ? 3 : 2);
            g.dispose();
        }
    }

    /** Difficulty choice: a brass-edged token that lifts when chosen; diamonds show how hard it is. */
    private final class LevelToken extends JButton {
        private static final long serialVersionUID = 1L;
        final Difficulty level;
        final int rank;
        private boolean chosenLevel;
        private float lift;   // 0..1, animated
        private final Timer anim = new Timer(16, e -> {
            float target = chosenLevel ? 1 : getModel().isRollover() && isEnabled() ? 0.45f : 0;   // a hovered card rises a little
            lift += (target - lift) * 0.28f;
            if (Math.abs(target - lift) < 0.02f) { lift = target; ((Timer) e.getSource()).stop(); }
            repaint();
        });
        LevelToken(Difficulty level, int rank) {   // level null: the Custom token
            this.level = level; this.rank = rank;
            String[] n = {"Easy", "Medium", "Hard", "Custom"};
            setName("difficulty" + n[rank]);
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setRolloverEnabled(true);   // hover effects also on macOS, where Swing buttons ignore the mouse by default
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(rank == 3 ? "Custom game: choose your own rules" : n[rank] + " difficulty");
            if (rank == 3) setToolTipText("Choose the board, question and surprise squares, the timer and the dice");
            setPreferredSize(new Dimension(128, 104));
            setMinimumSize(new Dimension(104, 104));
            getModel().addChangeListener(e -> { anim.restart(); repaint(); });
        }
        void setSelectedLevel(boolean on) {
            chosenLevel = on;
            putClientProperty("rhino.selected", on);
            getAccessibleContext().setAccessibleDescription(on ? "selected" : null);
            anim.restart();
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            float w = getWidth() - 2, h = getHeight() - 10, dy = 6 - lift * 6;
            g.translate(1, dy);
            if (lift > 0.01f) for (int i = 5; i >= 1; i--) {
                g.setColor(new Color(0, 0, 0, (int) (16 * lift)));
                g.fill(plate(-i + 1, 4 + i, w + 2 * i - 2, h, 4, 16));
            }
            Shape body = plate(0, 0, w, h, 4, 16);
            boolean hover = getModel().isRollover();
            if (Theme.mode() == Theme.Mode.LIGHT) { g.setColor(Theme.PANEL); g.fill(body); }   // a solid card on the light felt, so the shadow does not grey it
            g.setPaint(new GradientPaint(0, 0, new Color(240, 212, 140, (int) (14 + 44 * lift)), w, h,
                new Color(240, 212, 140, (int) (4 + 10 * lift))));
            g.fill(body);
            if (hover && !chosenLevel && isEnabled()) { g.setColor(Theme.HOVER_GLOW); g.fill(body); }   // same hover glow as the other buttons
            g.setColor(hover && !chosenLevel ? Theme.BRASS_LIGHT : Theme.trim((int) (60 + 195 * lift)));
            g.setStroke(new BasicStroke(1 + lift)); g.draw(body);
            String[] n = {"Easy", "Medium", "Hard", "Custom"};
            boolean narrow = w < 112;   // four tokens on a small window: smaller text, one line under the name
            float left = narrow ? 9 : 14;
            g.setFont(Fonts.ui(Fonts.Weight.BOLD, narrow ? 15f : 18f)); g.setColor(Theme.TEXT);
            g.drawString(n[rank], left, 28);
            if (level == null) {   // three slider lines: you set the rules
                for (int p = 0; p < 3; p++) {
                    float ly = 36 + p * 5.5f, knob = 14 + new float[]{18, 6, 26}[p];
                    g.setColor(Theme.trim(110)); g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(new Line2D.Float(left, ly, left + 36, ly));
                    g.setColor(Theme.BRASS_LIGHT); g.fill(new Ellipse2D.Float(knob - 14 + left - 2.5f, ly - 2.5f, 5, 5));
                }
                g.setFont(Fonts.ui(Fonts.Weight.REGULAR, narrow ? 11.5f : 12.5f)); g.setColor(Theme.SAND_LIGHT);
                g.drawString("Your rules", left, h - (narrow ? 13 : 30));
                if (!narrow) g.drawString("You choose", left, h - 13);
            } else {
                int[] track = {52, 116, 188};
                String[] dice = {"Standard die", "Boost die", "UltraBoost die"};
                for (int p = 0; p < 3; p++) {
                    g.setColor(p <= rank ? Theme.BRASS_LIGHT : Theme.trim(60));
                    Path2D d = new Path2D.Float(); float cx = left + 4 + p * 11, cy = 40;
                    d.moveTo(cx, cy - 4); d.lineTo(cx + 4, cy); d.lineTo(cx, cy + 4); d.lineTo(cx - 4, cy); d.closePath(); g.fill(d);
                }
                g.setFont(Fonts.ui(Fonts.Weight.REGULAR, narrow ? 11.5f : 12.5f)); g.setColor(Theme.SAND_LIGHT);
                g.drawString(track[rank] + " squares", left, h - (narrow ? 13 : 30));
                if (!narrow) g.drawString(dice[rank], left, h - 13);
            }
            if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(plate(-3, -3, w + 6, h + 6, 6, 18)); }
            g.dispose();
        }
    }

    /** How many players: three joined segments, the chosen one filled brass. Drives the hidden combo. */
    private final class CountPicker extends JPanel {
        private static final long serialVersionUID = 1L;
        final JToggleButton[] buttons = new JToggleButton[3];
        CountPicker() {
            super(new GridLayout(1, 3, 0, 0)); setOpaque(false);
            getAccessibleContext().setAccessibleName("Number of players");
            ButtonGroup group = new ButtonGroup();
            for (int k = 0; k < 3; k++) {
                int n = k + 2, index = k;
                JToggleButton b = new JToggleButton(String.valueOf(n)) {
                    private static final long serialVersionUID = 1L;
                    @Override protected void paintComponent(Graphics graphics) {
                        Graphics2D g = (Graphics2D) graphics.create();
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                        float w = getWidth(), h = getHeight(), r = h;
                        // round only the outer ends of the joined group
                        Shape shape = index == 0 ? new Area(new RoundRectangle2D.Float(0.5f, 0.5f, w + r, h - 1, r, r)) {{ intersect(new Area(new Rectangle2D.Float(0, 0, w, h))); }}
                            : index == 2 ? new Area(new RoundRectangle2D.Float(-r, 0.5f, w + r - 0.5f, h - 1, r, r)) {{ intersect(new Area(new Rectangle2D.Float(0, 0, w, h))); }}
                            : new Rectangle2D.Float(0, 0.5f, w, h - 1);
                        boolean on = isSelected(), over = getModel().isRollover();
                        if (on) {
                            g.setPaint(new GradientPaint(0, 0, new Color(0xF0D48C), 0, h, new Color(0xC9A24A)));
                            g.fill(shape);
                        } else {
                            g.setColor(Theme.glass(over ? 22 : 8)); g.fill(shape);
                        }
                        g.setColor(Theme.trim(on ? 220 : 110)); g.setStroke(new BasicStroke(1f)); g.draw(shape);
                        g.setFont(Fonts.ui(Fonts.Weight.BOLD, 16f));
                        FontMetrics fm = g.getFontMetrics(); String t = getText();
                        g.setColor(on ? Theme.ON_BRASS : Theme.TEXT);
                        g.drawString(t, (w - fm.stringWidth(t)) / 2f, (h - fm.getHeight()) / 2f + fm.getAscent());
                        if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new Rectangle2D.Float(2, 2, w - 4, h - 4)); }
                        g.dispose();
                    }
                };
                b.setName("playerCount" + n);
                b.getAccessibleContext().setAccessibleName(n + " players");
                b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false); b.setOpaque(false); b.setRolloverEnabled(true);
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                b.setPreferredSize(new Dimension(42, 38));
                b.addActionListener(e -> count.setSelectedItem(n));
                group.add(b); buttons[k] = b; add(b);
            }
            sync();
        }
        void sync() { buttons[(Integer) count.getSelectedItem() - 2].setSelected(true); }
    }

    /** A pill button: brass (primary) or outlined. */
    static class PillButton extends JButton {
        private static final long serialVersionUID = 1L;
        final boolean primary;
        PillButton(String name, String text, boolean primary) {
            super(text); this.primary = primary; setName(name);
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setRolloverEnabled(true);   // hover effects also on macOS, where Swing buttons ignore the mouse by default
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(Fonts.ui(primary ? Fonts.Weight.BOLD : Fonts.Weight.MEDIUM, primary ? 16f : 14f));
            setForeground(primary ? Theme.ON_BRASS : Theme.TEXT);
            setBorder(new EmptyBorder(0, primary ? 28 : 16, 0, primary ? 46 : 16));
            getModel().addChangeListener(e -> repaint());
        }
        @Override public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width + 8, primary ? 52 : 38);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float w = getWidth() - 1, h = getHeight() - 1;
            RoundRectangle2D.Float pill = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, h, h);
            boolean down = getModel().isPressed(), over = getModel().isRollover();
            if (primary) {
                g.setColor(Theme.trim(over ? 70 : 40)); g.setStroke(new BasicStroke(6f)); g.draw(pill);
                g.setPaint(new GradientPaint(0, 0, down ? new Color(0xC9A24A) : new Color(0xF0D48C), 0, h, down ? new Color(0xA8842F) : new Color(0xC9A24A)));
                g.fill(pill);
            } else {
                g.setColor(over ? Theme.HOVER_GLOW : Theme.glass(Theme.mode() == Theme.Mode.LIGHT ? 8 : 0)); g.fill(pill);
                g.setColor(over ? Theme.BRASS_LIGHT : Theme.trim(100)); g.setStroke(new BasicStroke(1f)); g.draw(pill);   // same hover glow as the other buttons
            }
            if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new RoundRectangle2D.Float(-1, -1, w + 2, h + 2, h + 2, h + 2)); }
            if (primary) {   // play arrow
                float ax = w - 34, ay = h / 2;
                Path2D a = new Path2D.Float(); a.moveTo(ax, ay - 7); a.lineTo(ax + 11, ay); a.lineTo(ax, ay + 7); a.closePath();
                g.setColor(getForeground()); g.fill(a);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    /**
     * A tilted preview of the chosen board on its wooden frame. The castles of seated players light up
     * in their colour; Medium and Hard add rings, question squares and surprise squares. Cross-fades when
     * the level changes. A picture only: the real board is built by the Model when the game starts.
     */
    private final class BoardPreview extends JPanel {
        private static final long serialVersionUID = 1L;
        private GameSettings shown = GameSettings.of(Difficulty.EASY), previous;
        private float mix = 1;
        private final Timer anim = new Timer(16, e -> { mix = Math.min(1, mix + 0.08f); repaint(); if (mix >= 1) ((Timer) e.getSource()).stop(); });
        BoardPreview() { setOpaque(false);
            setPreferredSize(new Dimension(420, 330)); setMinimumSize(new Dimension(220, 130));
            getAccessibleContext().setAccessibleName("Board preview");
        }
        void show(GameSettings rules) {
            if (rules.equals(shown)) { repaint(); return; }
            previous = shown; shown = rules; mix = 0; anim.restart();
            getAccessibleContext().setAccessibleDescription(rules.custom() ? "Custom game: " + rules.summary() : rules.board() + " board");
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float w = getWidth(), h = getHeight();
            if (previous != null && mix < 1) TableArt.paintTilted(g, w, h, previous, 1 - mix, this::seatOf);
            TableArt.paintTilted(g, w, h, shown, previous == null ? 1 : mix, this::seatOf);
            g.dispose();
        }

        private int seatOf(PlayerColor color) {
            int n = (Integer) count.getSelectedItem();
            for (int j = 0; j < n; j++) if (chosen[j] == color) return j;
            return -1;
        }
    }

}
