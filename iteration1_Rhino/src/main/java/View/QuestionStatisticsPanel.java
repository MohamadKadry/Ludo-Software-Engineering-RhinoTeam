package View;

import Model.Difficulty;
import Model.QuestionStatisticsStore;
import Model.QuestionStatisticsStore.Counts;
import Model.QuestionStatisticsStore.Row;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

/** Read-only question statistics, inside the authenticated admin screen. */
final class QuestionStatisticsPanel extends JPanel {
    private final GameActions actions;
    private final StatsModel model = new StatsModel();
    private final JTable table = new JTable(model);
    private final JComboBox<String> difficulty = new JComboBox<>(new String[]{"All levels", "Easy", "Medium", "Hard"});
    private final JLabel shown = value("questionStatsShown"), correct = value("questionStatsCorrect"),
            wrong = value("questionStatsWrong"), timeouts = value("questionStatsTimeouts"),
            accuracy = value("questionStatsAccuracy");
    private final JLabel note = Theme.label(" ", 12f, Fonts.Weight.REGULAR, Theme.MUTED);
    private final JLabel error = Theme.label(" ", 12f, Fonts.Weight.MEDIUM, Theme.ERROR);
    private List<Row> all = List.of();
    private boolean unavailable;

    QuestionStatisticsPanel(GameActions actions) {
        super(new BorderLayout(0, 12));
        this.actions = actions;
        setName("questionStatisticsPanel");
        setOpaque(false);
        setBorder(new EmptyBorder(10, 32, 6, 32));

        JPanel north = new JPanel(new BorderLayout(0, 12));
        north.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout(14, 0));
        heading.setOpaque(false);
        heading.add(Theme.label("Question statistics", 25f, Fonts.Weight.BOLD, Theme.TEXT), BorderLayout.WEST);
        JButton back = Theme.button("questionStatsBack", "Question bank", Theme.Kind.GHOST);
        back.setPreferredSize(new Dimension(160, 40));
        back.addActionListener(e -> actions.questionManagement());
        heading.add(back, BorderLayout.EAST);
        north.add(heading, BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(1, 5, 8, 0));
        cards.setOpaque(false);
        cards.add(card("Shown", shown));
        cards.add(card("Correct", correct));
        cards.add(card("Wrong", wrong));
        cards.add(card("Timed out", timeouts));
        cards.add(card("Accuracy", accuracy));
        north.add(cards, BorderLayout.CENTER);

        JPanel options = new JPanel(new BorderLayout(12, 0)); options.setOpaque(false);
        note.setName("questionStatsNote");
        options.add(note, BorderLayout.CENTER);
        difficulty.setName("questionStatsDifficulty");
        Theme.style(difficulty);
        difficulty.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13f));
        difficulty.setPreferredSize(new Dimension(140, 36));
        difficulty.addActionListener(e -> { refresh(); actions.adminActivity(); });
        options.add(difficulty, BorderLayout.EAST);
        north.add(options, BorderLayout.SOUTH);
        add(north, BorderLayout.NORTH);

        styleTable();
        JScrollPane scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE_SOFT));
        scroll.getViewport().setBackground(Theme.ROW);
        add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new GridLayout(2, 1, 0, 4)); footer.setOpaque(false);
        footer.add(Theme.label("Accuracy = correct / (correct + wrong + timed out). Unanswered questions are excluded.",
            12f, Fonts.Weight.REGULAR, Theme.MUTED));
        error.setName("questionStatsProblem");
        footer.add(error);
        add(footer, BorderLayout.SOUTH);
    }

    void show(List<Row> rows, String problem) {
        all = List.copyOf(rows);
        unavailable = rows.isEmpty() && problem != null;
        error.setText(problem == null ? " " : problem);
        error.setToolTipText(problem);
        refresh();
    }

    private void refresh() {
        int level = difficulty.getSelectedIndex();
        model.rows = all.stream().filter(r -> level <= 0 || r.question().difficulty() == Difficulty.values()[level - 1]).toList();
        model.fireTableDataChanged();
        Counts total = QuestionStatisticsStore.totals(model.rows);
        shown.setText(unavailable ? "—" : Long.toString(total.shown()));
        correct.setText(unavailable ? "—" : Long.toString(total.correct()));
        wrong.setText(unavailable ? "—" : Long.toString(total.wrong()));
        timeouts.setText(unavailable ? "—" : Long.toString(total.timeouts()));
        accuracy.setText(total.accuracy() == null ? "—" : total.accuracy() + "%");
        long unused = model.rows.stream().filter(r -> r.counts().shown() == 0).count();
        note.setText(unavailable ? "Statistics unavailable" :
            model.rows.size() + " current questions  ·  " + unused + " never shown");
    }

    private static JLabel value(String name) {
        JLabel label = Theme.label("—", 23f, Fonts.Weight.BOLD, Theme.TEXT);
        label.setName(name);
        return label;
    }

    private static JPanel card(String title, JLabel value) {
        JPanel card = new JPanel(new BorderLayout(0, 6));
        card.setOpaque(true);
        card.setBackground(Theme.ROW);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.LINE_SOFT),
                new EmptyBorder(12, 14, 12, 14)));
        card.add(Theme.label(title, 12f, Fonts.Weight.MEDIUM, Theme.SAND), BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        return card;
    }

    private void styleTable() {
        table.setName("questionStatisticsTable");
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.setRowHeight(36);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setBackground(Theme.ROW);
        table.setForeground(Theme.TEXT);
        table.setFont(Fonts.ui(Fonts.Weight.REGULAR, 13f));
        table.setSelectionBackground(Theme.ROW_SELECTED);
        table.setSelectionForeground(Theme.TEXT);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(10, 36));
        table.getTableHeader().setForeground(Theme.BRASS_LIGHT);
        table.getTableHeader().setBackground(Theme.HEAD);
        table.getTableHeader().setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, 12f));
        var headerRenderer = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, value, selected, focus, row, column) -> {
            Component component = headerRenderer.getTableCellRendererComponent(t, value, selected, focus, row, column);
            component.setBackground(Theme.HEAD);
            component.setForeground(Theme.BRASS_LIGHT);
            component.setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, 12f));
            if (component instanceof JLabel label) {
                label.setOpaque(true);
                label.setBorder(new EmptyBorder(0, 5, 0, 5));
            }
            return component;
        });
        DefaultTableCellRenderer cell = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean selected,
                    boolean focus, int row, int column) {
                super.getTableCellRendererComponent(t, v, selected, focus, row, column);
                setBackground(selected ? Theme.ROW_SELECTED : Theme.ROW);
                setForeground(Theme.TEXT);
                setBorder(new EmptyBorder(0, 7, 0, 7));
                setHorizontalAlignment(column == 2 ? LEFT : CENTER);
                setText(v == null ? "—" : column == 7 ? v + "%" : v.toString());
                setToolTipText(column == 2 && v != null ? v.toString() : null);
                return this;
            }
        };
        table.setDefaultRenderer(Object.class, cell);
        table.setDefaultRenderer(Long.class, cell);
        table.setDefaultRenderer(Integer.class, cell);
        int[] widths = {45, 70, 430, 70, 70, 70, 83, 82};
        for (int i = 0; i < widths.length; i++) {
            var column = table.getColumnModel().getColumn(i);
            column.setPreferredWidth(widths[i]);
            column.setMinWidth(i == 2 ? 160 : widths[i] - 8);
        }
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) { actions.adminActivity(); }
        });
        table.getTableHeader().addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e) { actions.adminActivity(); }
        });
    }

    private static final class StatsModel extends AbstractTableModel {
        private static final String[] COLUMNS = {"ID", "Level", "Question", "Shown", "Correct", "Wrong", "Timed out", "Accuracy"};
        private List<Row> rows = List.of();
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int column) { return COLUMNS[column]; }
        @Override public Class<?> getColumnClass(int column) {
            return column == 7 ? Integer.class : column >= 3 ? Long.class : String.class;
        }
        @Override public Object getValueAt(int row, int column) {
            Row r = rows.get(row);
            Counts c = r.counts();
            return switch (column) {
                case 0 -> r.question().id();
                case 1 -> r.question().difficulty().toString();
                case 2 -> r.question().prompt();
                case 3 -> c.shown();
                case 4 -> c.correct();
                case 5 -> c.wrong();
                case 6 -> c.timeouts();
                case 7 -> c.accuracy();
                default -> throw new IndexOutOfBoundsException();
            };
        }
    }
}
