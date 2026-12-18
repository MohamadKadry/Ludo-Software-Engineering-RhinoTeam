package View;

import Model.GameClock;
import Model.GameRecord;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Game history: a few totals and a table of finished games, newest first, read from the history CSV.
 * Read-only; the games are saved by the controller when a match ends.
 */
public final class HistoryPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy"), TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] COLUMNS = {"Game", "Date", "Started", "Level", "1st place", "2nd place", "3rd place", "4th place", "Duration"};
    private static final Color ROW = new Color(0x15372A), ROW_ALT = new Color(0x123124), ROW_SELECTED = new Color(0x22513C), HEAD = new Color(0x0F2A1F);

    private final Model model = new Model();
    private final JTable table = new JTable(model);
    private final JLabel played = stat(), champion = stat(), longest = stat();
    private final JLabel location = Theme.label(" ", 12f, Fonts.Weight.REGULAR, Theme.FAINT);
    private final JLabel problem = Theme.label(" ", 13f, Fonts.Weight.MEDIUM, Theme.ERROR);
    private final CardLayout body = new CardLayout();
    private final JPanel bodyPanel = new JPanel(body);

    public HistoryPanel(GameActions actions) {
        super(new BorderLayout());
        setOpaque(false);
        setName("historyPanel");

        JPanel header = new JPanel(new BorderLayout()); header.setOpaque(false);
        header.setBorder(new EmptyBorder(14, 32, 6, 32));
        header.add(MainWindow.brand(12f, 18), BorderLayout.WEST);
        JLabel title = Theme.label("GAME HISTORY", 12.5f, Fonts.Weight.MEDIUM, new Color(0xC9B07A));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(title, BorderLayout.CENTER);
JButton back = Theme.button("historyBack", "Main menu", Theme.Kind.GHOST);

back.setPreferredSize(new Dimension(160, 46));

back.addActionListener(e -> actions.mainMenu());
header.add(back, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel centre = new JPanel(new BorderLayout(0, 16)); centre.setOpaque(false);
        centre.setBorder(new EmptyBorder(14, 32, 8, 32));
        JPanel stats = new JPanel(new GridLayout(1, 3, 14, 0)); stats.setOpaque(false);
        stats.add(statCard("GAMES PLAYED", played)); stats.add(statCard("MOST WINS", champion)); stats.add(statCard("LONGEST GAME", longest));
        centre.add(stats, BorderLayout.NORTH);

        styleTable();
        JScrollPane scroll = new JScrollPane(table);
        scroll.setName("historyScroll");
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE_SOFT));
        scroll.getViewport().setBackground(ROW);
        scroll.setBackground(ROW);
        bodyPanel.setOpaque(false);
        bodyPanel.add(scroll, "table");
        bodyPanel.add(emptyState(actions), "empty");
        centre.add(bodyPanel, BorderLayout.CENTER);
        add(centre, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(16, 0)); footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(4, 32, 16, 32));
        location.setName("historyLocation"); problem.setName("historyProblem");
        footer.add(location, BorderLayout.WEST); footer.add(problem, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    /** Shows the given games (already newest first), where they are kept, and any problem reading or saving them. */
    public void show(List<GameRecord> games, String file, String trouble) {
        model.games = List.copyOf(games);
        model.fireTableDataChanged();
        body.show(bodyPanel, games.isEmpty() ? "empty" : "table");
        played.setText(String.valueOf(games.size()));
        Map<String, Long> wins = games.stream().collect(Collectors.groupingBy(g -> g.place(1), Collectors.counting()));
        Optional<Map.Entry<String, Long>> best = wins.entrySet().stream()
            .max(Comparator.<Map.Entry<String, Long>>comparingLong(Map.Entry::getValue).thenComparing(Map.Entry::getKey, Comparator.reverseOrder()));
        String bestText = best.map(e -> Bidi.isolate(e.getKey()) + "  ·  " + e.getValue()).orElse("—");
        Theme.setText(champion, bestText, Fonts.Weight.BOLD, 20f);
        longest.setText(games.stream().mapToLong(GameRecord::durationSeconds).max().stream()
            .mapToObj(GameClock::format).findFirst().orElse("—"));
        location.setText(file == null ? " " : "Saved in  " + file);
        location.setToolTipText(file);
        problem.setText(trouble == null ? " " : trouble);
        problem.setToolTipText(trouble);
    }

    JTable table() { return table; }

    // ------------------------------------------------------------------ parts

    private static JLabel stat() {
        JLabel l = Theme.label("—", 20f, Fonts.Weight.BOLD, Theme.TEXT);
        return l;
    }

    private static JComponent statCard(String caption, JLabel value) {
        JPanel card = new JPanel(new BorderLayout(0, 4)) {
            private static final long serialVersionUID = 1L;
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Shape plate = SetupPanel.plate(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, 4, 18);
                g.setColor(new Color(255, 255, 255, 12)); g.fill(plate);
                g.setColor(new Color(226, 194, 122, 60)); g.draw(plate);
                g.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(12, 18, 12, 18));
        card.add(Theme.label(caption, 11f, Fonts.Weight.SEMIBOLD, new Color(0xC9B07A)), BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        card.getAccessibleContext().setAccessibleName(caption.toLowerCase(Locale.ROOT));
        return card;
    }

    private JComponent emptyState(GameActions actions) {
        JPanel empty = new JPanel(new GridBagLayout()); empty.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0; c.anchor = GridBagConstraints.CENTER;
        c.gridy = 0; c.insets = new Insets(0, 0, 8, 0);
        empty.add(Theme.label("No finished games yet", 22f, Fonts.Weight.BOLD, Theme.TEXT), c);
        c.gridy = 1; c.insets = new Insets(0, 0, 22, 0);
        empty.add(Theme.label("When a match ends, it is saved here with its level, players and time.", 15f, Fonts.Weight.REGULAR, Theme.MUTED), c);
        JButton start = Theme.button("historyNewGame", "New game", Theme.Kind.PRIMARY);
        start.setPreferredSize(new Dimension(180, 46));
        start.addActionListener(e -> actions.newGame());
        c.gridy = 2; c.insets = new Insets(0, 0, 80, 0);
        empty.add(start, c);
        return empty;
    }

    private void styleTable() {
        table.setName("historyTable");
        table.getAccessibleContext().setAccessibleName("Finished games");
        table.setFillsViewportHeight(true);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setRowHeight(40);
        table.setBackground(ROW);
        table.setForeground(Theme.TEXT);
        table.setSelectionBackground(ROW_SELECTED);
        table.setSelectionForeground(Theme.TEXT);
        table.getTableHeader().setReorderingAllowed(false);
        table.setDefaultRenderer(Object.class, new Cell());
        JTableHeader head = table.getTableHeader();
        head.setPreferredSize(new Dimension(10, 36));
        head.setDefaultRenderer((t, value, selected, focus, row, column) -> {
            JLabel l = new JLabel(String.valueOf(value).toUpperCase(Locale.ROOT));
            l.setOpaque(true); l.setBackground(HEAD); l.setForeground(Theme.BRASS_LIGHT);
            l.setFont(Fonts.ui(Fonts.Weight.SEMIBOLD, 11.5f));
            l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BRASS),
                new EmptyBorder(0, 14, 0, 8)));
            return l;
        });
        TableColumnModel cols = table.getColumnModel();
        int[] widths = {64, 108, 80, 86, 140, 140, 140, 140, 96}, least = {56, 100, 72, 80, 70, 70, 70, 70, 90};
        for (int i = 0; i < widths.length; i++) { cols.getColumn(i).setPreferredWidth(widths[i]); cols.getColumn(i).setMinWidth(least[i]); }
    }

    private final class Cell extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, false, row, column);
            String text = value == null ? "" : value.toString();
            boolean winner = column == 4, faint = column == 0 || column == 2;
            setFont(column >= 4 && column <= 7 ? Fonts.forText(text, winner ? Fonts.Weight.BOLD : Fonts.Weight.MEDIUM, 14.5f)
                : Fonts.ui(column == 8 ? Fonts.Weight.SEMIBOLD : Fonts.Weight.REGULAR, 14f));
            setText(column >= 4 && column <= 7 && !text.isEmpty() ? Bidi.isolate(text) : text.isEmpty() ? "—" : text);
            setForeground(text.isEmpty() ? Theme.DISABLED : winner ? Theme.BRASS_LIGHT : faint ? Theme.MUTED : Theme.TEXT);
            setBackground(selected ? ROW_SELECTED : row % 2 == 0 ? ROW : ROW_ALT);
            setBorder(new EmptyBorder(0, 14, 0, 8));
            return this;
        }
    }

    private static final class Model extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        List<GameRecord> games = List.of();
        @Override public int getRowCount() { return games.size(); }
        @Override public int getColumnCount() { return COLUMNS.length; }
        @Override public String getColumnName(int column) { return COLUMNS[column]; }
        @Override public boolean isCellEditable(int row, int column) { return false; }
        @Override public Object getValueAt(int row, int column) {
            GameRecord g = games.get(row);
            return switch (column) {
                case 0 -> "#" + g.gameId();
                case 1 -> DATE.format(g.startedAt());
                case 2 -> TIME.format(g.startedAt());
                case 3 -> g.difficulty().toString();
                case 4, 5, 6, 7 -> g.place(column - 3);
                default -> GameClock.format(g.durationSeconds());
            };
        }
    }
}
