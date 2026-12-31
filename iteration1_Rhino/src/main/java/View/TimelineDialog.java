package View;

import Model.GameClock;
import Model.TurnManager.Event;
import java.awt.*;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import javax.swing.event.*;

final class TimelineDialog {
    private TimelineDialog() {}

    static String render(List<Event> events, String query) {
        String filter = query.strip().toLowerCase(Locale.ROOT);
        StringBuilder result = new StringBuilder();
        for (int i = events.size()-1; i >= 0; i--) {
            Event event = events.get(i);
            String line = GameClock.format(event.seconds()) + "    " + event.action() + "\n" + event.detail();
            if (line.toLowerCase(Locale.ROOT).contains(filter)) result.append(line).append("\n\n");
        }
        return result.isEmpty() ? "No matching events." : result.toString().stripTrailing();
    }

    static void show(Component parent, List<Event> events) {
        var dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), "Game timeline",
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        var panel = new JPanel(new BorderLayout(0,14));
        panel.setBorder(BorderFactory.createEmptyBorder(20,24,20,24));
        panel.setBackground(Theme.PANEL);
        var header = new JPanel(new BorderLayout(0,8));
        header.setOpaque(false);
        header.add(Theme.label("Game timeline", 23f, Fonts.Weight.BOLD, Theme.TEXT), BorderLayout.NORTH);
        var filter = Theme.textField("timelineSearch", "");
        var hint = Theme.label("Search by player or event", 14f, Fonts.Weight.MEDIUM, Theme.MUTED);
        hint.setLabelFor(filter);
        header.add(hint, BorderLayout.CENTER);
        header.add(filter, BorderLayout.SOUTH);
        panel.add(header, BorderLayout.NORTH);
        var text = new JTextArea();
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBackground(Theme.TABLE);
        text.setForeground(Theme.TEXT);
        text.setFont(new Font(Font.DIALOG, Font.PLAIN, 15));
        text.setMargin(new Insets(12,16,12,16));
        text.getAccessibleContext().setAccessibleName("Events, newest first");
        var scroll = new JScrollPane(text);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE_SOFT));
        panel.add(scroll, BorderLayout.CENTER);
        filter.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { refresh(); }
            public void removeUpdate(DocumentEvent e) { refresh(); }
            public void changedUpdate(DocumentEvent e) { refresh(); }
            private void refresh() {
                text.setText(render(events, filter.getText()));
                text.setCaretPosition(0);
            }
        });
        text.setText(render(events, ""));
        text.setCaretPosition(0);
        var footer = new JPanel(new BorderLayout(10,0));
        footer.setOpaque(false);
        footer.add(Theme.label("Newest first  ·  Last 250 events since start or resume", 13f,
                Fonts.Weight.MEDIUM, Theme.MUTED), BorderLayout.CENTER);
        var close = Theme.button("closeTimeline", "Close", Theme.Kind.PRIMARY);
        close.addActionListener(e -> dialog.dispose());
        footer.add(close, BorderLayout.EAST);
        panel.add(footer, BorderLayout.SOUTH);
        dialog.setContentPane(panel);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setSize(Math.min(650, parent.getWidth()), Math.min(560, parent.getHeight()));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }
}
