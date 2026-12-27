package View;

import Model.DiceKind;
import Model.Difficulty;
import Model.GameSettings;
import Model.PlayerColor;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * "Your own rules": the players build a custom game. Left: the board size and the dice. Right: how many
 * question squares of each level, how many surprise squares, and the question timer. In the middle a live
 * preview of the board shows the choices, with a short summary under it.
 *
 * <p>Only the choices are collected here; {@link GameSettings} checks them and the Model builds the game.
 * Component names (for tests): customBoardEasy/Medium/Hard, customDice{STANDARD|BOOST|ULTRABOOST|BOOST_ULTRA},
 * customEasyQuestions, customMediumQuestions, customHardQuestions, customSurprises (each with ...Minus, ...Plus,
 * ...Value), customTimerOn, customTimerSeconds, customTimerValue, customSummary, customApply, customCancel.
 */
public final class CustomGamePanel extends JPanel {
    private static final long serialVersionUID = 1L;

    private Difficulty board = Difficulty.MEDIUM;
    private DiceKind dice = DiceKind.BOOST;
    private final Map<Difficulty, Stepper> questions = new EnumMap<>(Difficulty.class);
    private final Stepper surprises = new Stepper("customSurprises", "Surprise squares", GameSettings.MAX_SURPRISES);
    private final Map<Difficulty, OptionRow> boards = new EnumMap<>(Difficulty.class);
    private final Map<DiceKind, OptionRow> diceRows = new EnumMap<>(DiceKind.class);
    private final Switch timerOn = new Switch();
    private final JSlider seconds = new JSlider(GameSettings.MIN_SECONDS, GameSettings.MAX_SECONDS, 45);
    private final JLabel secondsValue = Theme.label("45 s", 22f, Fonts.Weight.BOLD, Theme.TEXT);
    private final JLabel timerNote = Theme.label(" ", 12.5f, Fonts.Weight.REGULAR, Theme.SAND_LIGHT);
    private final JLabel questionTotal = Theme.label(" ", 12.5f, Fonts.Weight.MEDIUM, Theme.SAND_LIGHT);
    private final JLabel diceExample = Theme.label(" ", 12.5f, Fonts.Weight.REGULAR, Theme.SAND_LIGHT);
    private final JLabel summary = Theme.label(" ", 14f, Fonts.Weight.MEDIUM, Theme.SOFT_TEXT);
    private final Chips chips = new Chips();
    private final Preview preview;
    private boolean loading;

    public CustomGamePanel(Consumer<GameSettings> onApply, Runnable onCancel, ToIntFunction<PlayerColor> seatOf) {
        super(new BorderLayout());
        setOpaque(false);
        preview = new Preview(seatOf);

        // Header: brand, title, theme and back
        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        header.setBorder(new EmptyBorder(14, 32, 6, 32));
        header.add(MainWindow.brand(12f, 18), BorderLayout.WEST);
        JLabel title = Theme.label("NEW GAME  ·  YOUR OWN RULES", 12.5f, Fonts.Weight.MEDIUM, Theme.SAND);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title, BorderLayout.CENTER);
        JButton back = new SetupPanel.PillButton("customBack", "Back", false);
        back.addActionListener(e -> onCancel.run());
        header.add(ThemeSwitch.withToggle(back), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Left: board and dice. Middle: live preview. Right: questions, surprises and timer.
        JPanel main = new JPanel(new GridBagLayout()); main.setOpaque(false);
        main.setBorder(new EmptyBorder(4, 28, 0, 28));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0; c.fill = GridBagConstraints.BOTH; c.weighty = 1;
        c.gridx = 0; c.weightx = 0; c.insets = new Insets(0, 0, 0, 18); main.add(stack(boardSection(), diceSection()), c);
        c.gridx = 1; c.weightx = 1; c.insets = new Insets(0, 0, 0, 0); main.add(centre(), c);
        c.gridx = 2; c.weightx = 0; c.insets = new Insets(0, 18, 0, 0); main.add(stack(questionSection(), timerSection()), c);
        add(main, BorderLayout.CENTER);

        // Footer: cancel, what will be played, use these rules
        JPanel footer = new JPanel(new BorderLayout(16, 0)); footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(10, 32, 18, 32));
        JButton cancel = new SetupPanel.PillButton("customCancel", "Cancel", false);
        cancel.addActionListener(e -> onCancel.run());
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 7)); left.setOpaque(false); left.add(cancel);
        footer.add(left, BorderLayout.WEST);
        summary.setName("customSummary"); summary.setHorizontalAlignment(SwingConstants.CENTER);
        footer.add(summary, BorderLayout.CENTER);
        JButton apply = new SetupPanel.PillButton("customApply", "USE THESE RULES", true);
        apply.setMnemonic('U');
        apply.addActionListener(e -> onApply.accept(settings()));
        footer.add(apply, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        edit(GameSettings.customDefault());
    }

    // ------------------------------------------------------------------ the choices

    /** Shows the given rules, ready to change. */
    public void edit(GameSettings rules) {
        loading = true;
        board = rules.board(); dice = rules.dice();
        for (Difficulty d : Difficulty.values()) questions.get(d).setValue(rules.questions(d));
        surprises.setValue(rules.surprises());
        timerOn.setOn(rules.questionSeconds() > 0);
        if (rules.questionSeconds() > 0) seconds.setValue(rules.questionSeconds());
        loading = false;
        refresh();
    }

    /** The rules as chosen now. */
    public GameSettings settings() {
        return GameSettings.custom(board, questions.get(Difficulty.EASY).value(), questions.get(Difficulty.MEDIUM).value(),
            questions.get(Difficulty.HARD).value(), surprises.value(), timerOn.on ? seconds.getValue() : 0, dice);
    }

    private void refresh() {
        if (loading) return;
        for (Map.Entry<Difficulty, OptionRow> e : boards.entrySet()) e.getValue().setChosen(e.getKey() == board);
        for (Map.Entry<DiceKind, OptionRow> e : diceRows.entrySet()) e.getValue().setChosen(e.getKey() == dice);
        GameSettings s = settings();
        int q = s.totalQuestions();
        questionTotal.setText(q == 0 ? "No question squares: the game has no questions."
            : q + (q == 1 ? " question square" : " question squares") + " on the board");
        boolean timed = timerOn.on;
        seconds.setEnabled(timed && q > 0); timerOn.setEnabled(q > 0);
        secondsValue.setText(timed ? seconds.getValue() + " s" : "Off");
        secondsValue.setForeground(timed && q > 0 ? Theme.TEXT : Theme.MUTED);
        timerNote.setText(q == 0 ? "Add a question square to use the timer."
            : timed ? "Out of time counts as a wrong answer." : "Players can think as long as they like.");
        diceExample.setText(example(dice));
        summary.setText(s.summary());
        summary.setToolTipText(s.summary());
        chips.show(s);
        preview.show(s);
    }

    /** A worked example and the range of a move for the chosen dice. */
    private static String example(DiceKind kind) {
        return switch (kind) {
            case STANDARD -> "Example: a 4 moves 4 squares.";
            case BOOST -> "Example: 4 and Boost 3: 4 × 2 = 8 squares";
            case ULTRABOOST -> "Example: 4 and Ultra 6: 4 × 5 = 20 squares";
            case BOOST_ULTRA -> "4, Boost 3 and Ultra 6: 4 × (2+5) = 28";
        };
    }

    // ------------------------------------------------------------------ sections

    private JComponent boardSection() {
        Section s = new Section("BOARD", "How big is the table?");
        String[] rings = {"One ring  ·  52 squares", "Two rings  ·  116 squares", "Three rings  ·  188 squares"};
        for (Difficulty d : Difficulty.values()) {
            OptionRow row = new OptionRow("customBoard" + d, d + " board", rings[d.ordinal()], new BoardIcon(d));
            row.addActionListener(e -> { board = d; refresh(); });
            boards.put(d, row); s.body.add(row); s.body.add(Box.createVerticalStrut(4));
        }
        return s;
    }

    private JComponent diceSection() {
        Section s = new Section("DICE", "The step die, alone or with extra dice");
        String[][] text = {
            {"Standard die", "Move = step"},
            {"+ Boost die", "Move = step × (Boost − 1)"},
            {"+ UltraBoost die", "Move = step × (Ultra − 1)"},
            {"+ Boost + UltraBoost", "Both multipliers added together"}};
        for (DiceKind k : DiceKind.values()) {
            OptionRow row = new OptionRow("customDice" + k.name(), text[k.ordinal()][0], text[k.ordinal()][1], new DiceIcon(k));
            row.addActionListener(e -> { dice = k; refresh(); });
            diceRows.put(k, row); s.body.add(row); s.body.add(Box.createVerticalStrut(4));
        }
        diceExample.setName("customDiceExample");
        diceExample.setAlignmentX(LEFT_ALIGNMENT);
        s.body.add(diceExample);
        return s;
    }

    private JComponent questionSection() {
        Section s = new Section("QUESTION SQUARES", "0–3 of each level");
        String[] effect = {"± 1 step", "± 2 steps", "± 3 steps"};
        for (Difficulty d : Difficulty.values()) {
            Stepper st = new Stepper("custom" + d + "Questions", d + " questions", GameSettings.MAX_PER_LEVEL);
            questions.put(d, st);
            s.body.add(row(new SquareIcon(d), d.toString(), effect[d.ordinal()], st));
            s.body.add(Box.createVerticalStrut(6));
        }
        questionTotal.setName("customQuestionTotal"); questionTotal.setAlignmentX(LEFT_ALIGNMENT);
        s.body.add(questionTotal);
        s.body.add(Box.createVerticalStrut(10));
        s.body.add(row(new SquareIcon(null), "Surprises", "0–3 squares", surprises));
        return s;
    }

    private JComponent timerSection() {
        Section s = new Section("QUESTION TIMER", "No limit, or 30–60 seconds");
        timerOn.setName("customTimerOn");
        timerOn.getAccessibleContext().setAccessibleName("Question timer");
        timerOn.addActionListener(e -> { timerOn.setOn(!timerOn.on); refresh(); });
        secondsValue.setName("customTimerValue");
        JPanel top = new JPanel(new BorderLayout(10, 0)); top.setOpaque(false);
        JLabel name = Theme.label("Time limit", 14.5f, Fonts.Weight.SEMIBOLD, Theme.TEXT);
        top.add(timerOn, BorderLayout.WEST); top.add(name, BorderLayout.CENTER); top.add(secondsValue, BorderLayout.EAST);
        top.setAlignmentX(LEFT_ALIGNMENT); top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        s.body.add(top);
        seconds.setName("customTimerSeconds");
        seconds.getAccessibleContext().setAccessibleName("Seconds to answer");
        seconds.setOpaque(false); seconds.setUI(new SliderLook(seconds));
        seconds.setMajorTickSpacing(15); seconds.setMinorTickSpacing(5);
        seconds.setFocusable(true);
        seconds.addChangeListener(e -> refresh());
        seconds.setAlignmentX(LEFT_ALIGNMENT);
        seconds.setPreferredSize(new Dimension(220, 34)); seconds.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        s.body.add(Box.createVerticalStrut(4));
        s.body.add(seconds);
        JPanel scale = new JPanel(new BorderLayout()); scale.setOpaque(false);
        scale.add(Theme.label("30 s", 11.5f, Fonts.Weight.REGULAR, Theme.MUTED), BorderLayout.WEST);
        JLabel mid = Theme.label("45 s", 11.5f, Fonts.Weight.REGULAR, Theme.MUTED); mid.setHorizontalAlignment(SwingConstants.CENTER);
        scale.add(mid, BorderLayout.CENTER);
        scale.add(Theme.label("60 s", 11.5f, Fonts.Weight.REGULAR, Theme.MUTED), BorderLayout.EAST);
        scale.setAlignmentX(LEFT_ALIGNMENT); scale.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        s.body.add(scale);
        s.body.add(Box.createVerticalStrut(6));
        timerNote.setName("customTimerNote"); timerNote.setAlignmentX(LEFT_ALIGNMENT);
        s.body.add(timerNote);
        return s;
    }

    private JComponent centre() {
        JPanel col = new JPanel(new GridBagLayout()); col.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.weightx = 1; c.fill = GridBagConstraints.BOTH;
        c.gridy = 0; c.weighty = 1; col.add(preview, c);
        c.weighty = 0; c.fill = GridBagConstraints.NONE;
        JLabel tag = Theme.label("YOUR TABLE", 12f, Fonts.Weight.SEMIBOLD, Theme.SAND);
        c.gridy = 1; c.insets = new Insets(2, 0, 6, 0); col.add(tag, c);
        c.gridy = 2; c.insets = new Insets(0, 0, 8, 0); col.add(chips, c);
        col.addComponentListener(new java.awt.event.ComponentAdapter() {   // the chips wrap to the new width
            @Override public void componentResized(java.awt.event.ComponentEvent e) { chips.revalidate(); }
        });
        return col;
    }

    private static JComponent stack(JComponent top, JComponent bottom) {
        JPanel col = new JPanel(new GridBagLayout()); col.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.fill = GridBagConstraints.BOTH; c.weightx = 1;
        c.gridy = 0; c.weighty = 0; col.add(top, c);
        c.gridy = 1; c.insets = new Insets(12, 0, 0, 0); col.add(bottom, c);
        c.gridy = 2; c.weighty = 1; c.insets = new Insets(0, 0, 0, 0); col.add(Box.createGlue(), c);
        return col;
    }

    /** One line in a section: an icon, a name with a short note under it, and a control on the right. */
    private static JComponent row(JComponent icon, String name, String note, JComponent control) {
        JPanel row = new JPanel(new BorderLayout(10, 0)); row.setOpaque(false);
        row.add(icon, BorderLayout.WEST);
        JPanel text = new JPanel(new GridLayout(2, 1)); text.setOpaque(false);
        text.add(Theme.label(name, 14.5f, Fonts.Weight.SEMIBOLD, Theme.TEXT));
        text.add(Theme.label(note, 12f, Fonts.Weight.REGULAR, Theme.SAND_LIGHT));
        row.add(text, BorderLayout.CENTER);
        row.add(control, BorderLayout.EAST);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        return row;
    }

    // ------------------------------------------------------------------ painting

    @Override protected void paintComponent(Graphics graphics) { Theme.paintFelt(graphics, getWidth(), getHeight()); }

    /** The soft plate behind a section, like the seats on the setup screen. */
    static void paintPlate(Graphics2D g, float w, float h) {
        for (int i = 4; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, 14));
            g.fill(SetupPanel.plate(-i + 2, 6 - i + i * 1.5f, w + 2 * i - 4, h, 4, 22));
        }
        Shape body = SetupPanel.plate(0.5f, 0.5f, w - 1, h - 1, 4, 22);
        if (Theme.mode() == Theme.Mode.LIGHT) g.setColor(Theme.PANEL);
        else g.setPaint(new GradientPaint(0, 0, Theme.glass(18), 0, h, Theme.glass(6)));
        g.fill(body);
        g.setColor(Theme.trim(60)); g.setStroke(new BasicStroke(1f)); g.draw(body);
    }

    /** A titled plate whose {@code body} holds its controls in a column. */
    private static final class Section extends JPanel {
        private static final long serialVersionUID = 1L;
        final JPanel body = new JPanel();
        Section(String title, String subtitle) {
            super(new BorderLayout(0, 8)); setOpaque(false);
            setBorder(new EmptyBorder(12, 16, 12, 16));
            getAccessibleContext().setAccessibleName(title.charAt(0) + title.substring(1).toLowerCase(java.util.Locale.ROOT));
            JPanel head = new JPanel(new GridLayout(2, 1)); head.setOpaque(false);
            head.add(Theme.label(title, 12f, Fonts.Weight.SEMIBOLD, Theme.SAND));
            head.add(Theme.label(subtitle, 12.5f, Fonts.Weight.REGULAR, Theme.SOFT_TEXT));
            add(head, BorderLayout.NORTH);
            body.setOpaque(false); body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
            add(body, BorderLayout.CENTER);
        }
        @Override public Dimension getPreferredSize() { return new Dimension(300, super.getPreferredSize().height); }
        @Override public Dimension getMinimumSize() { return new Dimension(260, super.getPreferredSize().height); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            paintPlate(g, getWidth(), getHeight());
            g.dispose();
        }
    }

    /** A choice in a list (one of several): icon, name and note; the chosen one has a brass edge and a filled dot. */
    private static final class OptionRow extends JButton {
        private static final long serialVersionUID = 1L;
        private final String title, note;
        private final JComponent icon;
        private boolean chosen;
        OptionRow(String name, String title, String note, JComponent icon) {
            this.title = title; this.note = note; this.icon = icon;
            setName(name);
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setRolloverEnabled(true);   // hover effects also on macOS
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            getAccessibleContext().setAccessibleName(title + ", " + note);
            setToolTipText(note);
            setAlignmentX(LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(258, 42)); setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            getModel().addChangeListener(e -> repaint());
        }
        void setChosen(boolean on) {
            chosen = on; putClientProperty("rhino.selected", on);
            getAccessibleContext().setAccessibleDescription(on ? "selected" : null);
            repaint();
        }
        boolean chosen() { return chosen; }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            float w = getWidth() - 1, h = getHeight() - 1;
            RoundRectangle2D.Float box = new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, 14, 14);
            boolean over = getModel().isRollover();
            if (chosen) {
                for (int i = 3; i >= 1; i--) {
                    g.setColor(new Color(240, 212, 140, 18 / i)); g.setStroke(new BasicStroke(1 + i * 2.5f)); g.draw(box);
                }
                g.setColor(new Color(240, 212, 140, Theme.mode() == Theme.Mode.LIGHT ? 70 : 40)); g.fill(box);
            } else {
                g.setColor(over ? Theme.HOVER_GLOW : Theme.glass(6)); g.fill(box);
            }
            g.setColor(chosen ? Theme.BRASS_LIGHT : over ? Theme.BRASS_LIGHT : Theme.trim(70));
            g.setStroke(new BasicStroke(chosen ? 1.8f : 1f)); g.draw(box);
            // icon
            Graphics2D ig = (Graphics2D) g.create(8, (int) (h - 34) / 2, 34, 34);
            icon.setSize(34, 34); icon.paint(ig); ig.dispose();
            // text
            g.setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, 14f)); g.setColor(Theme.TEXT);
            g.drawString(title, 52, h / 2 - 2);
            g.setFont(Fonts.ui(Fonts.Weight.REGULAR, 11.5f)); g.setColor(Theme.SAND_LIGHT);
            g.drawString(fit(g, note, w - 52 - 34), 52, h / 2 + 13);
            // radio dot
            float cx = w - 18, cy = h / 2;
            g.setColor(chosen ? Theme.BRASS_LIGHT : Theme.trim(110)); g.setStroke(new BasicStroke(1.5f));
            g.draw(new Ellipse2D.Float(cx - 7, cy - 7, 14, 14));
            if (chosen) g.fill(new Ellipse2D.Float(cx - 3.5f, cy - 3.5f, 7, 7));
            if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new RoundRectangle2D.Float(-1, -1, w + 2, h + 2, 16, 16)); }
            g.dispose();
        }
        private static String fit(Graphics2D g, String text, float width) {
            FontMetrics fm = g.getFontMetrics();
            if (fm.stringWidth(text) <= width) return text;
            String t = text;
            while (t.length() > 1 && fm.stringWidth(t + "…") > width) t = t.substring(0, t.length() - 1);
            return t + "…";
        }
    }

    /** A number with round − and + buttons on each side; the buttons stop at 0 and at the maximum. */
    final class Stepper extends JPanel {
        private static final long serialVersionUID = 1L;
        private final int max;
        private int value;
        private final JButton minus, plus;
        private final JLabel shown = Theme.label("0", 18f, Fonts.Weight.BOLD, Theme.TEXT);
        Stepper(String name, String spoken, int max) {
            super(new FlowLayout(FlowLayout.RIGHT, 4, 4)); setOpaque(false);
            this.max = max; setName(name);
            getAccessibleContext().setAccessibleName(spoken);
            minus = round(name + "Minus", "−", "One less " + spoken.toLowerCase(java.util.Locale.ROOT));
            plus = round(name + "Plus", "+", "One more " + spoken.toLowerCase(java.util.Locale.ROOT));
            minus.addActionListener(e -> setValue(value - 1));
            plus.addActionListener(e -> setValue(value + 1));
            shown.setName(name + "Value"); shown.setHorizontalAlignment(SwingConstants.CENTER);
            shown.setPreferredSize(new Dimension(22, 30));
            add(minus); add(shown); add(plus);
        }
        int value() { return value; }
        void setValue(int v) {
            value = Math.max(0, Math.min(max, v));
            shown.setText(Integer.toString(value));
            minus.setEnabled(value > 0); plus.setEnabled(value < max);
            refresh();
        }
        private JButton round(String name, String text, String spoken) {
            JButton b = new JButton(text) {
                private static final long serialVersionUID = 1L;
                @Override protected void paintComponent(Graphics graphics) {
                    Graphics2D g = (Graphics2D) graphics.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    float s = Math.min(getWidth(), getHeight()) - 2;
                    Ellipse2D.Float o = new Ellipse2D.Float(1, 1, s, s);
                    boolean on = isEnabled(), over = getModel().isRollover() && on, down = getModel().isPressed() && on;
                    g.setColor(down ? Theme.trim(90) : over ? Theme.HOVER_GLOW : Theme.glass(on ? 10 : 3)); g.fill(o);
                    g.setColor(over ? Theme.BRASS_LIGHT : Theme.trim(on ? 130 : 45)); g.setStroke(new BasicStroke(1.2f)); g.draw(o);
                    float cx = 1 + s / 2, cy = 1 + s / 2, a = s * 0.22f;
                    g.setColor(on ? Theme.TEXT : Theme.DISABLED); g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(new Line2D.Float(cx - a, cy, cx + a, cy));
                    if (getText().equals("+")) g.draw(new Line2D.Float(cx, cy - a, cx, cy + a));
                    if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new Ellipse2D.Float(0, 0, s + 1, s + 1)); }
                    g.dispose();
                }
            };
            b.setName(name);
            b.getAccessibleContext().setAccessibleName(spoken);
            b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false); b.setOpaque(false);
            b.setRolloverEnabled(true);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setPreferredSize(new Dimension(30, 30));
            return b;
        }
    }

    /** An on/off switch: a brass track with the knob on the right when on. */
    private final class Switch extends JButton {
        private static final long serialVersionUID = 1L;
        boolean on;
        Switch() {
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(48, 28));
            getModel().addChangeListener(e -> repaint());
        }
        void setOn(boolean value) { on = value; sync(); }
        private void sync() {
            putClientProperty("rhino.selected", on);
            getAccessibleContext().setAccessibleDescription(on ? "on" : "off");
            setToolTipText(on ? "The question timer is on" : "No time limit");
            repaint();
        }
        @Override public boolean isSelected() { return on; }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float w = getWidth() - 2, h = 24, y = (getHeight() - h) / 2f;
            RoundRectangle2D.Float track = new RoundRectangle2D.Float(1, y, w, h, h, h);
            boolean live = on && isEnabled();
            if (live) g.setPaint(new GradientPaint(0, y, new Color(0xF0D48C), 0, y + h, new Color(0xC9A24A)));
            else g.setColor(Theme.glass(getModel().isRollover() && isEnabled() ? 26 : 12));
            g.fill(track);
            g.setColor(live ? Theme.trim(200) : Theme.trim(isEnabled() ? 110 : 45)); g.setStroke(new BasicStroke(1f)); g.draw(track);
            float k = h - 6, kx = on ? 1 + w - k - 3 : 4;
            g.setColor(new Color(0, 0, 0, 50)); g.fill(new Ellipse2D.Float(kx, y + 4, k, k));
            g.setColor(isEnabled() ? (live ? Color.WHITE : Theme.TEXT) : Theme.DISABLED); g.fill(new Ellipse2D.Float(kx, y + 3, k, k));
            if (isFocusOwner()) { g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new RoundRectangle2D.Float(-1, y - 2, w + 4, h + 4, h + 4, h + 4)); }
            g.dispose();
        }
    }

    /** The slider in the felt style: a thin track filled brass up to a round knob. */
    private static final class SliderLook extends BasicSliderUI {
        SliderLook(JSlider slider) { super(slider); }
        @Override public void paintTrack(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Rectangle t = trackRect; float cy = t.y + t.height / 2f;
            g.setColor(Theme.glass(30)); g.fill(new RoundRectangle2D.Float(t.x, cy - 3, t.width, 6, 6, 6));
            g.setColor(Theme.trim(80)); g.draw(new RoundRectangle2D.Float(t.x, cy - 3, t.width, 6, 6, 6));
            if (slider.isEnabled()) {
                float x = thumbRect.x + thumbRect.width / 2f;
                g.setPaint(new GradientPaint(0, cy - 3, new Color(0xF0D48C), 0, cy + 3, new Color(0xC9A24A)));
                g.fill(new RoundRectangle2D.Float(t.x, cy - 3, x - t.x, 6, 6, 6));
            }
            g.dispose();
        }
        @Override public void paintThumb(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Rectangle r = thumbRect; float s = 18, x = r.x + (r.width - s) / 2f, y = r.y + (r.height - s) / 2f;
            g.setColor(new Color(0, 0, 0, 60)); g.fill(new Ellipse2D.Float(x, y + 1.5f, s, s));
            g.setColor(slider.isEnabled() ? Color.WHITE : Theme.DISABLED); g.fill(new Ellipse2D.Float(x, y, s, s));
            g.setColor(slider.isEnabled() ? new Color(0xC9A24A) : Theme.trim(60)); g.setStroke(new BasicStroke(2f)); g.draw(new Ellipse2D.Float(x, y, s, s));
            g.dispose();
        }
        @Override protected Dimension getThumbSize() { return new Dimension(20, 20); }
        @Override public void paintFocus(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Rectangle r = thumbRect;
            g.setColor(Theme.FOCUS); g.setStroke(new BasicStroke(2f)); g.draw(new Ellipse2D.Float(r.x - 1, r.y - 1 + (r.height - 20) / 2f, 22, 22));
            g.dispose();
        }
        @Override public void paintTicks(Graphics g) { }
    }

    // ------------------------------------------------------------------ icons

    /** A small flat board of the given size. */
    private static final class BoardIcon extends JComponent {
        private static final long serialVersionUID = 1L;
        private final Difficulty level;
        BoardIcon(Difficulty level) { this.level = level; setPreferredSize(new Dimension(34, 34)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float s = Math.min(getWidth(), getHeight());
            g.translate(s / 2, s / 2);
            TableArt.paint(g, level, s - 2, 1, c -> c.ordinal());
            g.dispose();
        }
    }

    /** The dice of a choice: the white step die, with a blue Boost die and/or a gold UltraBoost die. */
    private static final class DiceIcon extends JComponent {
        private static final long serialVersionUID = 1L;
        private final DiceKind kind;
        DiceIcon(DiceKind kind) { this.kind = kind; setPreferredSize(new Dimension(34, 34)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            List<Color> faces = new ArrayList<>();
            faces.add(DiceView.BODY);
            if (kind == DiceKind.BOOST || kind == DiceKind.BOOST_ULTRA) faces.add(DiceView.BOOST_ACCENT);
            if (kind == DiceKind.ULTRABOOST || kind == DiceKind.BOOST_ULTRA) faces.add(DiceView.ULTRA_ACCENT);
            int n = faces.size();
            float size = n == 1 ? 24 : n == 2 ? 19 : 15, step = n == 1 ? 0 : (34 - size) / (n - 1);
            for (int i = 0; i < n; i++) {
                float x = i * step, y = n == 1 ? 5 : (i % 2 == 0 ? 2 : 34 - size - 2);
                if (n == 1) x = 5;
                RoundRectangle2D.Float die = new RoundRectangle2D.Float(x, y, size, size, size * 0.3f, size * 0.3f);
                g.setColor(new Color(0, 0, 0, 60)); g.fill(new RoundRectangle2D.Float(x, y + 1.5f, size, size, size * 0.3f, size * 0.3f));
                g.setColor(faces.get(i)); g.fill(die);
                g.setColor(DiceView.EDGE); g.setStroke(new BasicStroke(1f)); g.draw(die);
                g.setColor(i == 0 ? DiceView.PIP : Color.WHITE);
                float p = size * 0.16f, c = size / 2;
                int pips = i == 0 ? 5 : i == 1 && kind != DiceKind.ULTRABOOST ? 3 : 6;
                for (float[] at : pipSpots(pips)) g.fill(new Ellipse2D.Float(x + c + at[0] * size * 0.27f - p / 2, y + c + at[1] * size * 0.27f - p / 2, p, p));
            }
            g.dispose();
        }
        private static float[][] pipSpots(int n) {
            return switch (n) {
                case 3 -> new float[][]{{-1, -1}, {0, 0}, {1, 1}};
                case 5 -> new float[][]{{-1, -1}, {1, -1}, {0, 0}, {-1, 1}, {1, 1}};
                default -> new float[][]{{-1, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {1, 1}};
            };
        }
    }

    /** A question square of a level (green, yellow, red with "?"), or the dark surprise square with "!" when {@code level} is null. */
    private static final class SquareIcon extends JComponent {
        private static final long serialVersionUID = 1L;
        private final Difficulty level;
        SquareIcon(Difficulty level) { this.level = level; setPreferredSize(new Dimension(34, 34)); }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            float s = 28, x = 3, y = 3;
            Color fill = level == null ? new Color(0x2B2238) : switch (level) {
                case EASY -> Theme.piece(PlayerColor.GREEN); case MEDIUM -> Theme.piece(PlayerColor.YELLOW); case HARD -> Theme.piece(PlayerColor.RED);
            };
            RoundRectangle2D.Float tile = new RoundRectangle2D.Float(x, y, s, s, 8, 8);
            g.setColor(new Color(0, 0, 0, 55)); g.fill(new RoundRectangle2D.Float(x, y + 1.5f, s, s, 8, 8));
            g.setColor(fill); g.fill(tile);
            g.setColor(new Color(0xE2C27A)); g.setStroke(new BasicStroke(1.4f)); g.draw(tile);
            String mark = level == null ? "!" : "?";
            g.setFont(Fonts.ui(Fonts.Weight.BOLD, 17f));
            g.setColor(level == null ? new Color(0xE2C27A) : level == Difficulty.MEDIUM ? new Color(0x1D2433) : Color.WHITE);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(mark, x + (s - fm.stringWidth(mark)) / 2f, y + (s + fm.getAscent() - fm.getDescent()) / 2f);
            g.dispose();
        }
    }

    /** A live, tilted picture of the board with the chosen squares; cross-fades when the rules change. */
    private static final class Preview extends JPanel {
        private static final long serialVersionUID = 1L;
        private final ToIntFunction<PlayerColor> seatOf;
        private GameSettings shown, previous;
        private float mix = 1;
        private final Timer anim = new Timer(16, e -> { mix = Math.min(1, mix + 0.1f); repaint(); if (mix >= 1) ((Timer) e.getSource()).stop(); });
        Preview(ToIntFunction<PlayerColor> seatOf) {
            this.seatOf = seatOf; setOpaque(false);
            setPreferredSize(new Dimension(380, 300)); setMinimumSize(new Dimension(200, 170));
            getAccessibleContext().setAccessibleName("Board preview");
        }
        void show(GameSettings s) {
            if (s.equals(shown)) return;
            previous = shown; shown = s; mix = previous == null ? 1 : 0; anim.restart();
            getAccessibleContext().setAccessibleDescription(s.summary());
        }
        @Override protected void paintComponent(Graphics graphics) {
            if (shown == null) return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float w = getWidth(), h = getHeight();
            if (previous != null && mix < 1) TableArt.paintTilted(g, w, h, previous, 1 - mix, seatOf);
            TableArt.paintTilted(g, w, h, shown, previous == null ? 1 : mix, seatOf);
            g.dispose();
        }
    }

    /** The rules as small round labels under the preview: squares, questions, surprises, timer and dice. */
    private static final class Chips extends JPanel {
        private static final long serialVersionUID = 1L;
        private final List<String> items = new ArrayList<>();
        Chips() { setOpaque(false); setName("customChips"); setMinimumSize(new Dimension(200, 32)); }
        void show(GameSettings s) {
            items.clear();
            items.add(s.squares() + " squares");
            int q = s.totalQuestions();
            items.add(q + (q == 1 ? " question" : " questions"));
            items.add(s.surprises() + (s.surprises() == 1 ? " surprise" : " surprises"));
            items.add(s.questionSeconds() == 0 ? "no timer" : s.questionSeconds() + " s");
            items.add(switch (s.dice()) { case STANDARD -> "1 die"; case BOOST -> "Boost"; case ULTRABOOST -> "UltraBoost"; case BOOST_ULTRA -> "Boost + Ultra"; });
            getAccessibleContext().setAccessibleName(String.join(", ", items));
            revalidate(); repaint();
        }
        List<String> items() { return items; }
        /** One row when it fits the room the column gives; otherwise the chips wrap onto more rows. */
        @Override public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(Fonts.ui(Fonts.Weight.SEMIBOLD, 12.5f));
            int one = 0; for (String t : items) one += fm.stringWidth(t) + 24 + 8;
            int room = getParent() == null || getParent().getWidth() <= 0 ? one : Math.min(one, getParent().getWidth());
            int n = rows(fm, room).size();
            return new Dimension(room, n * 26 + (n - 1) * 6 + 6);
        }
        @Override public Dimension getMinimumSize() { return getPreferredSize(); }   // never cut a row off
        private List<List<String>> rows(FontMetrics fm, float width) {
            List<List<String>> rows = new ArrayList<>(); List<String> line = new ArrayList<>(); float used = -8;
            for (String t : items) {   // fill a row, then start the next one
                float w = fm.stringWidth(t) + 24;
                if (!line.isEmpty() && used + 8 + w > width) { rows.add(line); line = new ArrayList<>(); used = -8; }
                line.add(t); used += 8 + w;
            }
            rows.add(line);
            return rows;
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, 12.5f));
            FontMetrics fm = g.getFontMetrics();
            float gap = 8, pad = 12, h = 26;
            List<List<String>> rows = rows(fm, getWidth());
            float y0 = Math.max(0, (getHeight() - rows.size() * h - (rows.size() - 1) * 6) / 2f);
            for (int r = 0; r < rows.size(); r++) {
            float total = -gap;
            for (String t : rows.get(r)) total += fm.stringWidth(t) + 2 * pad + gap;
            float x = Math.max(0, (getWidth() - total) / 2), y = y0 + r * (h + 6);
            for (String t : rows.get(r)) {
                float w = fm.stringWidth(t) + 2 * pad;
                RoundRectangle2D.Float pill = new RoundRectangle2D.Float(x, y, w, h, h, h);
                g.setColor(Theme.mode() == Theme.Mode.LIGHT ? Theme.PANEL : Theme.glass(16)); g.fill(pill);
                g.setColor(Theme.trim(120)); g.draw(pill);
                g.setColor(Theme.TEXT);
                g.drawString(t, x + pad, y + (h + fm.getAscent() - fm.getDescent()) / 2f);
                x += w + gap;
            }
            }
            g.dispose();
        }
    }
}
