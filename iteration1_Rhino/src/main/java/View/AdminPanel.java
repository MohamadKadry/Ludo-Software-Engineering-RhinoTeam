package View;

import Model.Difficulty;
import Model.Question;
import Model.QuestionCatalog;
import Model.QuestionStatisticsStore;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Question management (admin only): the question bank on the left with a level
 * filter and search, and an
 * editor on the right for adding, changing and deleting questions. Every action
 * goes to the controller,
 * which checks the admin session through the protected question repository.
 * While open, it asks the
 * controller every few seconds whether the session has ended.
 */
public final class AdminPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final String[] LEVEL_NAMES = { "Easy", "Medium", "Hard" };

    private final GameActions actions;
    private final Model model = new Model();
    private final JTable table = new JTable(model);
    private final JTextField search = Theme.textField("adminSearch", "");
    private final JToggleButton[] filters = new JToggleButton[4];
    private final JLabel counts = Theme.label(" ", 13f, Fonts.Weight.MEDIUM, Theme.MUTED);
    private final JLabel status = Theme.label(" ", 13.5f, Fonts.Weight.MEDIUM, Theme.MUTED);
    private final JLabel location = Theme.label(" ", 12f, Fonts.Weight.REGULAR, Theme.FAINT);
    private final JLabel editorTitle = Theme.label("New question", 18f, Fonts.Weight.BOLD, Theme.TEXT);
    private final JToggleButton[] levels = new JToggleButton[3];
    private final JTextArea prompt = new JTextArea(3, 20);
    private final JTextField[] answers = new JTextField[4];
    private final JRadioButton[] correct = new JRadioButton[4];
    private final JButton save, delete, restore;
    private final CardLayout body = new CardLayout();
    private final JPanel bodyPanel = new JPanel(body);
    private final JLabel damagedText = Theme.label(" ", 15f, Fonts.Weight.REGULAR, Theme.MUTED);
    private final Timer sessionCheck;
    private final QuestionStatisticsPanel statistics;
    private List<Question> all = List.of();
    private String editing; // the question number being edited, or null for a new question

    public AdminPanel(GameActions actions) {
        super(new BorderLayout());
        this.actions = actions;
        setOpaque(false);
        setName("adminPanel");

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(new EmptyBorder(14, 32, 6, 32));
        header.add(MainWindow.brand(12f, 18), BorderLayout.WEST);
        JLabel title = Theme.label("QUESTION MANAGEMENT  ·  ADMIN", 12.5f, Fonts.Weight.MEDIUM, Theme.SAND);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title, BorderLayout.CENTER);
        JButton logout = Theme.button("adminLogout", "Log out", Theme.Kind.GHOST);
        logout.setPreferredSize(new Dimension(140, 46));
        logout.setToolTipText("Close question management and return to the main menu");
        logout.addActionListener(e -> {
            if (MainWindow.of(this).choose(
                    "Confirm logout",
                    "Are you sure you want to log out?",
                    MainWindow.text(
                            "You will return to the main menu."),
                    new String[] { "Cancel", "Log out" },
                    0) == 1) {

                actions.adminLogout();
            }
        });
        header.add(ThemeSwitch.withToggle(logout), BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        save = Theme.button("adminSave", "Save question", Theme.Kind.PRIMARY);
        delete = Theme.button("adminDelete", "Delete", Theme.Kind.GHOST);
        restore = Theme.button("adminRestore", "Restore the built-in questions", Theme.Kind.PRIMARY);

        JPanel main = new JPanel(new GridBagLayout());
        main.setOpaque(false);
        main.setBorder(new EmptyBorder(10, 32, 6, 32));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0;
        c.fill = GridBagConstraints.BOTH;
        c.weighty = 1;
        c.gridx = 0;
        c.weightx = 1;
        c.insets = new Insets(0, 0, 0, 18);
        main.add(bankColumn(), c);
        c.gridx = 1;
        c.weightx = 0;
        c.insets = new Insets(0, 0, 0, 0);
        main.add(editor(), c);
        bodyPanel.setOpaque(false);
        bodyPanel.add(main, "bank");
        bodyPanel.add(damaged(), "damaged");
        statistics = new QuestionStatisticsPanel(actions);
        bodyPanel.add(statistics, "statistics");
        add(bodyPanel, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(16, 0));
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(4, 32, 14, 32));
        location.setName("adminLocation");
        status.setName("adminStatus");
        footer.add(location, BorderLayout.WEST);
        footer.add(status, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);

        save.addActionListener(
                e -> actions.saveQuestion(editing, level(), prompt.getText(), answerTexts(), correctIndex()));
        delete.addActionListener(e -> {
            if (editing == null)
                return;
            Difficulty level = all.stream().filter(q -> q.id().equals(editing)).map(Question::difficulty).findFirst()
                    .orElse(null);
            if (level != null
                    && all.stream().filter(q -> q.difficulty() == level).count() <= QuestionCatalog.MINIMUM_PER_LEVEL) {
                MainWindow.of(this).choose("Cannot delete", "Question #" + editing + " cannot be deleted",
                        MainWindow.text(level + " needs at least " + QuestionCatalog.MINIMUM_PER_LEVEL
                                + " questions, so none can be deleted. Add one first."),
                        new String[] { "OK" }, 0);
                return;
            }
            if (MainWindow.of(this).choose("Delete question", "Delete question #" + editing + "?",
                    MainWindow.text("Players will no longer get this question. This cannot be undone."),
                    new String[] { "Keep it", "Delete" }, 1) == 1)
                actions.deleteQuestion(editing);
        });
        restore.addActionListener(e -> {
            if (MainWindow.of(this).choose("Restore questions", "Restore the built-in questions?",
                    MainWindow.text(
                            "The damaged question file is replaced by the built-in questions that ship with the game. Questions added by admins are lost."),
                    new String[] { "Cancel", "Restore" }, 1) == 1)
                actions.restoreQuestions();
        });
        sessionCheck = new Timer(5_000, e -> {
            if (isShowing())
                actions.adminCheck();
        });
        sessionCheck.setRepeats(true);
        newQuestion();
    }

    /**
     * Shows the bank; {@code message} is a result or problem to show;
     * {@code damaged} when the file cannot be used.
     */
    public void show(List<Question> questions, String file, String message, boolean error, boolean damaged) {
        all = List.copyOf(questions);
        body.show(bodyPanel, damaged ? "damaged" : "bank");
        damagedText.setText("<html><div style='width:460px;text-align:center'>" + escape(message == null ? "" : message)
                + "<br><br>Players get the built-in questions until this is fixed.</div></html>");
        location.setText(file == null ? " " : "Saved encrypted in  " + file + "   ·   changes are logged");
        location.setToolTipText(file);
        long[] n = new long[3];
        for (Question q : all)
            n[q.difficulty().ordinal()]++;
        counts.setText("Easy " + n[0] + "  ·  Medium " + n[1] + "  ·  Hard " + n[2] + "   (at least "
                + QuestionCatalog.MINIMUM_PER_LEVEL + " each)");
        applyFilter();
        String keep = editing;
        if (keep != null && all.stream().anyMatch(q -> q.id().equals(keep)))
            select(keep);
        else
            newQuestion();
        message(damaged ? null : message, error);
        sessionCheck.start();
    }

    public void showStatistics(List<QuestionStatisticsStore.Row> rows, String problem) {
        statistics.show(rows, problem);
        body.show(bodyPanel, "statistics");
        location.setText("Question statistics are stored locally.");
        location.setToolTipText(null);
        message(null, false);
        sessionCheck.start();
    }

    public void message(String text, boolean error) {
        status.setText(text == null ? " " : text);
        status.setToolTipText(text);
        status.setForeground(error ? Theme.ERROR : Theme.OK);
    }

    /** Selects a question in the table and loads it into the editor. */
    public void select(String id) {
        for (int row = 0; row < model.rows.size(); row++)
            if (model.rows.get(row).id().equals(id)) {
                table.getSelectionModel().setSelectionInterval(row, row);
                table.scrollRectToVisible(table.getCellRect(row, 0, true));
                return;
            }
        all.stream().filter(q -> q.id().equals(id)).findFirst().ifPresent(this::load);
    }

    @Override
    public void removeNotify() {
        sessionCheck.stop();
        super.removeNotify();
    }

    // ------------------------------------------------------------------ the bank

    private JComponent bankColumn() {
        JPanel col = new JPanel(new BorderLayout(0, 10));
        col.setOpaque(false);
        JPanel tools = new JPanel(new BorderLayout(0, 8));
        tools.setOpaque(false);
        JPanel seg = new JPanel(new GridLayout(1, 4, 6, 0));
        seg.setOpaque(false);
        ButtonGroup g = new ButtonGroup();
        String[] names = { "All", "Easy", "Medium", "Hard" };
        for (int i = 0; i < 4; i++) {
            JToggleButton b = toggle("adminFilter" + names[i], names[i]);
            b.addActionListener(e -> {
                applyFilter();
                actions.adminActivity();
            });
            g.add(b);
            filters[i] = b;
            seg.add(b);
        }
        filters[0].setSelected(true);
        tools.add(seg, BorderLayout.NORTH);
        search.getAccessibleContext().setAccessibleName("Search questions");
        search.setToolTipText("Search the questions and answers");
        search.getDocument().addDocumentListener(changes(() -> {
            applyFilter();
            actions.adminActivity();
        }));
        search.setPreferredSize(new Dimension(10, 38));
        JPanel find = new JPanel(new BorderLayout(10, 0));
        find.setOpaque(false);
        JLabel searchLabel = Theme.label("SEARCH", 11f, Fonts.Weight.SEMIBOLD, Theme.SAND);
        searchLabel.setLabelFor(search);
        find.add(searchLabel, BorderLayout.WEST);
        find.add(search, BorderLayout.CENTER);
        tools.add(find, BorderLayout.CENTER);
        JButton stats = Theme.button("adminQuestionStatistics", "Question statistics", Theme.Kind.SECONDARY);
        stats.setPreferredSize(new Dimension(120, 40));
        stats.addActionListener(e -> actions.questionStatistics());
        tools.add(stats, BorderLayout.SOUTH);
        col.add(tools, BorderLayout.NORTH);

        styleTable();
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE_SOFT));
        scroll.getViewport().setBackground(Theme.ROW);
        col.add(scroll, BorderLayout.CENTER);
        col.add(counts, BorderLayout.SOUTH);
        return col;
    }

    private void applyFilter() {
        int f = 0;
        for (int i = 0; i < 4; i++)
            if (filters[i].isSelected())
                f = i;
        String needle = search.getText().strip().toLowerCase(Locale.ROOT);
        List<Question> rows = new ArrayList<>();
        for (Question q : all) {
            if (f > 0 && q.difficulty().ordinal() != f - 1)
                continue;
            if (!needle.isEmpty() && !(q.prompt() + " " + String.join(" ", q.options()) + " #" + q.id())
                    .toLowerCase(Locale.ROOT).contains(needle))
                continue;
            rows.add(q);
        }
        model.rows = rows;
        model.fireTableDataChanged();
        if (editing != null)
            for (int row = 0; row < rows.size(); row++)
                if (rows.get(row).id().equals(editing))
                    table.getSelectionModel().setSelectionInterval(row, row);
    }

    private void styleTable() {
        table.setName("questionTable");
        table.getAccessibleContext().setAccessibleName("Questions");
        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setRowHeight(38);
        table.setBackground(Theme.ROW);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
                    int row, int column) {
                super.getTableCellRendererComponent(t, value, selected, false, row, column);
                String text = value == null ? "" : value.toString();
                setFont(column >= 2 ? Fonts.forText(text, Fonts.Weight.MEDIUM, 14f)
                        : Fonts.ui(Fonts.Weight.REGULAR, 13.5f));
                setText(column >= 2 ? Bidi.isolate(text) : text);
                setForeground(column == 0 ? Theme.MUTED : column == 3 ? Theme.OK_SOFT : Theme.TEXT);
                setBackground(selected ? Theme.ROW_SELECTED : row % 2 == 0 ? Theme.ROW : Theme.ROW_ALT);
                setBorder(new EmptyBorder(0, 12, 0, 8));
                setToolTipText(column >= 2 ? text : null);
                return this;
            }
        });
        JTableHeader head = table.getTableHeader();
        head.setPreferredSize(new Dimension(10, 34));
        head.setDefaultRenderer((t, value, selected, focus, row, column) -> {
            JLabel l = new JLabel(String.valueOf(value).toUpperCase(Locale.ROOT));
            l.setOpaque(true);
            l.setBackground(Theme.HEAD);
            l.setForeground(Theme.BRASS_LIGHT);
            l.setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, 11.5f));
            l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BRASS),
                    new EmptyBorder(0, 12, 0, 8)));
            return l;
        });
        int[] widths = { 48, 78, 320, 170 }, least = { 44, 70, 120, 90 };
        for (int i = 0; i < 4; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            table.getColumnModel().getColumn(i).setMinWidth(least[i]);
        }
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting())
                return;
            int row = table.getSelectedRow();
            if (row >= 0 && row < model.rows.size()) {
                load(model.rows.get(row));
                actions.adminActivity();
            }
        });
    }

    // ------------------------------------------------------------------ the editor

    private JComponent editor() {
        JPanel card = new JPanel(new GridBagLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Shape plate = SetupPanel.plate(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 4, 22);
                g.setColor(Theme.glass(14));
                g.fill(plate);
                g.setColor(Theme.trim(70));
                g.draw(plate);
                g.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(18, 20, 18, 20));
        card.setPreferredSize(new Dimension(380, 10));
        card.setMinimumSize(new Dimension(330, 10));
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.anchor = GridBagConstraints.NORTHWEST;

        JButton fresh = Theme.button("adminNew", "+ New", Theme.Kind.GHOST);
        fresh.setToolTipText("Start a new question");
        fresh.addActionListener(e -> {
            table.clearSelection();
            newQuestion();
            actions.adminActivity();
        });
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(editorTitle, BorderLayout.WEST);
        top.add(fresh, BorderLayout.EAST);
        c.gridy = 0;
        c.insets = new Insets(0, 0, 12, 0);
        card.add(top, c);

        c.gridy = 1;
        c.insets = new Insets(0, 0, 4, 0);
        card.add(caption("LEVEL"), c);
        JPanel seg = new JPanel(new GridLayout(1, 3, 6, 0));
        seg.setOpaque(false);
        ButtonGroup g = new ButtonGroup();
        for (int i = 0; i < 3; i++) {
            levels[i] = toggle("editLevel" + LEVEL_NAMES[i], LEVEL_NAMES[i]);
            levels[i].addActionListener(e -> actions.adminActivity());
            g.add(levels[i]);
            seg.add(levels[i]);
        }
        c.gridy = 2;
        c.insets = new Insets(0, 0, 12, 0);
        card.add(seg, c);

        c.gridy = 3;
        c.insets = new Insets(0, 0, 4, 0);
        card.add(caption("QUESTION"), c);
        prompt.setName("editPrompt");
        prompt.getAccessibleContext().setAccessibleName("Question text");
        prompt.setLineWrap(true);
        prompt.setWrapStyleWord(true);
        prompt.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 15f));
        prompt.setForeground(Theme.TEXT);
        prompt.setCaretColor(Theme.TEXT);
        prompt.setBackground(Theme.PANEL);
        prompt.setBorder(new EmptyBorder(8, 10, 8, 10));
        oneLine(prompt);
        prompt.getDocument().addDocumentListener(changes(() -> {
            bidi(prompt);
            actions.adminActivity();
        }));
        JScrollPane promptScroll = new JScrollPane(prompt);
        promptScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        promptScroll.setPreferredSize(new Dimension(10, 84));
        promptScroll.setMinimumSize(new Dimension(10, 84));
        c.gridy = 4;
        c.insets = new Insets(0, 0, 12, 0);
        card.add(promptScroll, c);

        c.gridy = 5;
        c.insets = new Insets(0, 0, 4, 0);
        card.add(caption("ANSWERS  ·  MARK THE CORRECT ONE"), c);
        ButtonGroup right = new ButtonGroup();
        for (int i = 0; i < 4; i++) {
            int index = i;
            correct[i] = new JRadioButton();
            correct[i].setName("editCorrect" + i);
            correct[i].getAccessibleContext().setAccessibleName("Answer " + (i + 1) + " is correct");
            correct[i].setOpaque(false);
            correct[i].setFocusPainted(false);
            correct[i].setIcon(new Mark(false));
            correct[i].setSelectedIcon(new Mark(true));
            correct[i].addActionListener(e -> actions.adminActivity());
            right.add(correct[i]);
            answers[i] = Theme.textField("editAnswer" + i, "");
            answers[i].getAccessibleContext().setAccessibleName("Answer " + (i + 1));
            oneLine(answers[i]);
            answers[i].getDocument().addDocumentListener(changes(() -> {
                bidi(answers[index]);
                actions.adminActivity();
            }));
            answers[i].setMinimumSize(new Dimension(10, 40));
            answers[i].setPreferredSize(new Dimension(10, 40));
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.add(correct[i], BorderLayout.WEST);
            row.add(answers[i], BorderLayout.CENTER);
            c.gridy = 6 + i;
            c.insets = new Insets(0, 0, 8, 0);
            card.add(row, c);
        }

        for (JButton b : new JButton[] { save, delete }) {
            Dimension d = new Dimension(Math.max(b == save ? 160 : 110, b.getPreferredSize().width + 10), 44);
            b.setPreferredSize(d);
            b.setMinimumSize(d);
        }
        JPanel buttons = new JPanel(new BorderLayout(10, 0));
        buttons.setOpaque(false);
        buttons.add(delete, BorderLayout.WEST);
        buttons.add(save, BorderLayout.EAST);
        c.gridy = 10;
        c.insets = new Insets(10, 0, 0, 0);
        card.add(buttons, c);
        c.gridy = 11;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        card.add(Box.createGlue(), c);
        return card;
    }

    private JComponent damaged() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.insets = new Insets(0, 0, 10, 0);
        p.add(Theme.label("The question file cannot be used", 22f, Fonts.Weight.BOLD, Theme.TEXT), c);
        c.gridy = 1;
        c.insets = new Insets(0, 0, 22, 0);
        p.add(damagedText, c);
        c.gridy = 2;
        c.insets = new Insets(0, 0, 80, 0);
        p.add(restore, c);
        return p;
    }

    private void newQuestion() {
        editing = null;
        editorTitle.setText("New question");
        for (int i = 0; i < 3; i++)
            levels[i].setSelected(false);
        int f = 0;
        for (int i = 0; i < 4; i++)
            if (filters[i].isSelected())
                f = i;
        levels[f > 0 ? f - 1 : 0].setSelected(true);
        prompt.setText("");
        for (int i = 0; i < 4; i++) {
            answers[i].setText("");
            correct[i].setSelected(false);
        }
        correct[0].setSelected(true);
        delete.setEnabled(false);
        save.setText("Add question");
    }

    private void load(Question q) {
        editing = q.id();
        editorTitle.setText("Question #" + q.id());
        levels[q.difficulty().ordinal()].setSelected(true);
        prompt.setText(q.prompt());
        prompt.setCaretPosition(0);
        for (int i = 0; i < 4; i++) {
            answers[i].setText(q.options().get(i));
            answers[i].setCaretPosition(0);
        }
        correct[q.correctIndex()].setSelected(true);
        delete.setEnabled(true);
        save.setText("Save changes");
    }

    private Difficulty level() {
        for (int i = 0; i < 3; i++)
            if (levels[i].isSelected())
                return Difficulty.values()[i];
        return null;
    }

    private int correctIndex() {
        for (int i = 0; i < 4; i++)
            if (correct[i].isSelected())
                return i;
        return -1;
    }

    private List<String> answerTexts() {
        List<String> l = new ArrayList<>();
        for (JTextField f : answers)
            l.add(f.getText());
        return l;
    }

    // ------------------------------------------------------------------ helpers

    private static JLabel caption(String text) {
        return Theme.label(text, 11f, Fonts.Weight.SEMIBOLD, Theme.SAND);
    }

    private static JToggleButton toggle(String name, String text) {
        JToggleButton b = new JToggleButton(text);
        b.setName(name);
        b.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13.5f));
        b.setFocusPainted(false);
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setRolloverEnabled(true);   // hover effect also on macOS
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(Math.max(64, b.getPreferredSize().width + 10), 34));
        b.setMinimumSize(new Dimension(56, 34));
        b.setUI(new javax.swing.plaf.basic.BasicToggleButtonUI() {
            @Override
            public void paint(Graphics graphics, JComponent c) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                AbstractButton a = (AbstractButton) c;
                boolean on = a.isSelected(), over = a.getModel().isRollover();
                java.awt.geom.RoundRectangle2D.Float r = new java.awt.geom.RoundRectangle2D.Float(0.5f, 0.5f,
                        c.getWidth() - 1, c.getHeight() - 1, 10, 10);
                if (on) {
                    g.setPaint(new GradientPaint(0, 0, Theme.BRASS_TOP, 0, c.getHeight(), Theme.BRASS_LOW));
                    g.fill(r);
                } else {
                    g.setColor(Theme.glass(over ? 22 : 8));
                    g.fill(r);
                    g.setColor(Theme.trim(110));
                    g.draw(r);
                }
                g.setFont(c.getFont());
                FontMetrics fm = g.getFontMetrics();
                g.setColor(on ? Theme.ON_BRASS : Theme.TEXT);
                g.drawString(a.getText(), (c.getWidth() - fm.stringWidth(a.getText())) / 2f,
                        (c.getHeight() - fm.getHeight()) / 2f + fm.getAscent());
                if (a.isFocusOwner()) {
                    g.setColor(Theme.FOCUS);
                    g.setStroke(new BasicStroke(2f));
                    g.draw(new java.awt.geom.RoundRectangle2D.Float(2, 2, c.getWidth() - 4, c.getHeight() - 4, 8, 8));
                }
                g.dispose();
            }
        });
        return b;
    }

    /**
     * Line breaks and tabs become spaces as they are typed or pasted: a question is
     * one line in the bank.
     */
    private static void oneLine(javax.swing.text.JTextComponent field) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr)
                    throws BadLocationException {
                super.insertString(fb, offset, text == null ? null : text.replaceAll("[\\t\\r\\n]+", " "), attr);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                    throws BadLocationException {
                super.replace(fb, offset, length, text == null ? null : text.replaceAll("[\\t\\r\\n]+", " "), attrs);
            }
        });
    }

    private static void bidi(javax.swing.text.JTextComponent field) {
        SwingUtilities.invokeLater(() -> {
            String text = field.getText();
            ComponentOrientation o = Bidi.startsRightToLeft(text) ? ComponentOrientation.RIGHT_TO_LEFT
                    : ComponentOrientation.LEFT_TO_RIGHT;
            if (!o.equals(field.getComponentOrientation()))
                field.setComponentOrientation(o);
            field.setFont(Fonts.forText(text, Fonts.Weight.MEDIUM, field instanceof JTextArea ? 15f : 14f));
        });
    }

    private static DocumentListener changes(Runnable r) {
        return new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                r.run();
            }

            public void removeUpdate(DocumentEvent e) {
                r.run();
            }

            public void changedUpdate(DocumentEvent e) {
                r.run();
            }
        };
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Radio mark for the correct answer: a brass check when chosen. */
    private record Mark(boolean on) implements Icon {
        @Override
        public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (on) {
                g.setPaint(new GradientPaint(x, y, Theme.BRASS_TOP, x, y + 22, Theme.BRASS_LOW));
                g.fillOval(x, y, 22, 22);
                g.setColor(Theme.ON_BRASS);
                g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawPolyline(new int[] { x + 6, x + 10, x + 16 }, new int[] { y + 11, y + 15, y + 7 }, 3);
            } else {
                g.setColor(Theme.trim(130));
                g.setStroke(new BasicStroke(1.5f));
                g.drawOval(x + 1, y + 1, 20, 20);
            }
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return 22;
        }

        @Override
        public int getIconHeight() {
            return 22;
        }
    }

    private static final class Model extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = { "#", "Level", "Question", "Correct answer" };
        List<Question> rows = List.of();

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Question q = rows.get(row);
            return switch (column) {
                case 0 -> q.id();
                case 1 -> q.difficulty().toString();
                case 2 -> q.prompt();
                default -> q.options().get(q.correctIndex());
            };
        }
    }

    JTable table() {
        return table;
    }
}
