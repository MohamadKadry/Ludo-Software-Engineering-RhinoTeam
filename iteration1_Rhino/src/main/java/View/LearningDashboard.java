package View;

import Model.Difficulty;
import Model.GameSnapshot.PlayerView;
import Model.LearningReport;
import Model.LearningReport.Attempt;
import Model.Question;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/** A read-only match summary. Practice has no reference to the controller or live game. */
final class LearningDashboard extends JPanel {
    private static final long serialVersionUID = 1L;
    private final List<PlayerView> players;
    private final List<Attempt> attempts;
    private final Runnable close;
    private int seat, page;
    private boolean mistakesOnly;
    private LearningReport report;

    LearningDashboard(List<PlayerView> players, List<Attempt> attempts, Runnable close) {
        super(new BorderLayout());
        this.players = List.copyOf(players);
        this.attempts = List.copyOf(attempts);
        this.close = close;
        setName("learningDashboard");
        setBackground(Theme.TABLE);
        select(0);
    }

    private static JPanel row(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    private void select(int index) {
        seat = index;
        page = 0;
        report = LearningReport.forPlayer(attempts, players.get(seat).id());
        mistakesOnly = !report.missed().isEmpty();
        summary();
    }

    private JPanel header(String heading) {
        JPanel h = row(new BorderLayout(14, 0));
        h.add(Theme.label(heading, 25, true), BorderLayout.CENTER);
        JButton done = Theme.button("closeLearning", "Back to board", Theme.Kind.GHOST);
        done.addActionListener(e -> close.run());
        h.add(done, BorderLayout.EAST);
        return h;
    }

    private void summary() {
        removeAll();
        JPanel layout = Theme.feltPanel(new BorderLayout(0, 15));
        layout.setBorder(new EmptyBorder(18, 22, 20, 22));
        add(layout);
        JPanel top = row(new BorderLayout(0, 12));
        top.add(header("Learning dashboard"), BorderLayout.NORTH);
        JPanel tabs = row(new GridLayout(1, players.size(), 8, 0));
        for (int i = 0; i < players.size(); i++) {
            int index = i;
            var player = players.get(i);
            JButton tab = Theme.button("learnPlayer" + i, player.name(),
                    seat == i ? Theme.Kind.PRIMARY : Theme.Kind.SECONDARY);
            tab.setFont(Fonts.forText(player.name(), Fonts.Weight.SEMIBOLD, 15f));
            tab.setPreferredSize(new Dimension(100, 38));
            tab.setToolTipText(player.name() + " · " + player.color().label());
            tab.addActionListener(e -> select(index));
            tabs.add(tab);
        }
        top.add(tabs, BorderLayout.CENTER);
        layout.add(top, BorderLayout.NORTH);
        JPanel center = row(new BorderLayout(0, 14));
        layout.add(center);
        JPanel stats = row(new GridLayout(1, 2, 14, 0));
        var score = Theme.card(new BorderLayout(12, 0));
        score.add(new ScoreRing(report), BorderLayout.WEST);
        JPanel counts = row(new GridLayout(4, 1));
        counts.add(Theme.overline("Match answers"));
        JLabel total = Theme.label(report.correct() + " of " + report.total() + " correct", 18, true);
        total.setName("learnTotal");
        counts.add(total);
        counts.add(Theme.label((report.total() - report.correct() - report.timeouts()) + " incorrect", 14, false));
        counts.add(Theme.label(report.timeouts() + " timed out", 14, false));
        score.add(counts);
        stats.add(score);
        var levels = Theme.card(new GridLayout(3, 1, 0, 6));
        for (var d : Difficulty.values()) {
            var part = report.level(d);
            JPanel line = row(new BorderLayout(10, 0));
            JLabel label = Theme.label(d.toString(), 14, true);
            label.setPreferredSize(new Dimension(68, 22));
            line.add(label, BorderLayout.WEST);
            JLabel fraction = Theme.label(part.total() == 0 ? "–" : part.correct() + " / " + part.total(), 14, false);
            fraction.setHorizontalAlignment(SwingConstants.RIGHT);
            fraction.setPreferredSize(new Dimension(74, 22));
            line.add(fraction, BorderLayout.EAST);
            line.add(new Bar(part));
            levels.add(line);
        }
        stats.add(levels);
        center.add(stats, BorderLayout.NORTH);
        JPanel review = Theme.card(new BorderLayout(0, 10));
        center.add(review);
        if (report.total() == 0) {
            JLabel empty = Theme.label(attempts.isEmpty() ? "No questions were answered in this match."
                    : "This player didn’t answer any questions.", 17, true);
            empty.setName("learnEmpty");
            empty.setHorizontalAlignment(SwingConstants.CENTER);
            review.add(empty);
            JLabel hint = Theme.label("Try Medium, Hard or a Custom board with question squares.", 14, false);
            hint.setHorizontalAlignment(SwingConstants.CENTER);
            review.add(hint, BorderLayout.SOUTH);
        } else {
            List<Attempt> list = mistakesOnly ? report.missed() : report.attempts();
            Attempt a = list.get(page);
            Question q = a.question();
            JPanel nav = row(new BorderLayout(8, 0));
            String mode = mistakesOnly ? "Missed" : "All answers";
            nav.add(Theme.label(mode + "   " + (page + 1) + " / " + list.size() + "     ·     " + q.difficulty()
                    + "     ·     " + (a.timedOut() ? "Timed out" : a.correct() ? "Correct" : "Incorrect"),
                    15f, Fonts.Weight.SEMIBOLD, Theme.TEXT));
            JButton filter = Theme.button("learnFilter", mistakesOnly ? "All answers" : "Missed only", Theme.Kind.GHOST);
            filter.setVisible(!report.missed().isEmpty() && report.correct() > 0);
            filter.addActionListener(e -> { mistakesOnly = !mistakesOnly; page = 0; summary(); });
            nav.add(filter, BorderLayout.EAST);
            review.add(nav, BorderLayout.NORTH);
            JPanel content = row(new BorderLayout(0, 12));
            content.add(wrapped(q.prompt(), 17, Theme.TEXT), BorderLayout.NORTH);
            JPanel answers = row(new GridLayout(1, 2, 20, 0));
            answers.add(answer("Your answer", a.timedOut() ? "No answer in time" : q.options().get(a.choice()),
                    a.correct() ? Theme.OK : Theme.ERROR));
            answers.add(answer("Correct answer", q.options().get(q.correctIndex()), Theme.OK));
            content.add(answers);
            JScrollPane scroll = new JScrollPane(content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                    JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.setBorder(null);
            scroll.getViewport().setBackground(Theme.PANEL);
            scroll.getVerticalScrollBar().setUnitIncrement(16);
            review.add(scroll);
            JPanel bottom = row(new BorderLayout());
            JPanel buttons = row(new FlowLayout(FlowLayout.LEFT, 5, 0));
            JButton prev = Theme.button("learnPrev", "Previous", Theme.Kind.GHOST);
            JButton next = Theme.button("learnNext", "Next", Theme.Kind.SECONDARY);
            prev.setEnabled(page > 0);
            next.setEnabled(page + 1 < list.size());
            prev.addActionListener(e -> { page--; summary(); });
            next.addActionListener(e -> { page++; summary(); });
            buttons.add(prev); buttons.add(next);
            bottom.add(buttons, BorderLayout.WEST);
            JButton retry = Theme.button("learnRetry", "Try again", Theme.Kind.PRIMARY);
            retry.setVisible(!a.correct());
            retry.addActionListener(e -> practice(q));
            bottom.add(retry, BorderLayout.EAST);
            review.add(bottom, BorderLayout.SOUTH);
        }
        refresh();
    }

    private static JPanel answer(String label, String text, Color color) {
        JPanel p = row(new BorderLayout(0, 4));
        p.add(Theme.overline(label), BorderLayout.NORTH);
        p.add(wrapped(text, 15, color));
        return p;
    }

    private static JTextArea wrapped(String text, int size, Color color) {
        JTextArea area = new JTextArea(text);
        area.setFont(Fonts.forText(text, Fonts.Weight.MEDIUM, size));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setForeground(color);
        area.setOpaque(false);
        area.setColumns(12);
        return area;
    }

    private void practice(Question q) {
        removeAll();
        JPanel layout = Theme.feltPanel(new BorderLayout(0, 10));
        layout.setBorder(new EmptyBorder(16, 22, 16, 22));
        add(layout);
        layout.add(header("Practice  ·  " + q.difficulty()), BorderLayout.NORTH);
        QuestionPanel panel = new QuestionPanel();
        layout.add(panel);
        JPanel footer = row(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.add(Theme.label("Practice won’t change your score.", 14, false));
        JButton back = Theme.button("learnBack", "Back to review", Theme.Kind.GHOST);
        back.addActionListener(e -> summary());
        footer.add(back);
        JButton check = Theme.button("learnCheck", "Confirm answer", Theme.Kind.PRIMARY);
        check.setEnabled(false);
        panel.setChoiceListener(i -> check.setEnabled(true));
        panel.showQuestion(q.prompt(), q.options(), i -> {
            check.setEnabled(false);
            boolean ok = q.isCorrect(i);
            panel.showResult(ok, q.correctIndex(), i, ok ? "Correct! Your match results are unchanged."
                    : "The right answer was: " + q.options().get(q.correctIndex()));
        });
        check.addActionListener(e -> panel.confirmChoice());
        footer.add(check);
        layout.add(footer, BorderLayout.SOUTH);
        refresh();
    }

    private void refresh() { revalidate(); repaint(); }

    private static final class ScoreRing extends JComponent {
        private static final long serialVersionUID = 1L;
        private final LearningReport score;
        ScoreRing(LearningReport score) {
            this.score = score;
            setPreferredSize(new Dimension(100, 100));
            setToolTipText("Accuracy: " + score.accuracy());
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int x = getWidth()/2, y = getHeight()/2, r = Math.min(x,y) - 7;
            g.setStroke(new BasicStroke(8, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.LINE); g.drawOval(x-r, y-r, 2*r, 2*r);
            g.setColor(Theme.BRASS);
            if (score.total()>0) g.drawArc(x-r,y-r,2*r,2*r,90,-Math.round(360f*score.correct()/score.total()));
            g.setFont(Fonts.ui(Fonts.Weight.BOLD, 22f));
            g.setColor(Theme.TEXT);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(score.accuracy(), x-fm.stringWidth(score.accuracy())/2, y+(fm.getAscent()-fm.getDescent())/2);
            g.dispose();
        }
    }

    private static final class Bar extends JComponent {
        private static final long serialVersionUID = 1L;
        private final LearningReport part;
        Bar(LearningReport part) { this.part = part; }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int y = getHeight()/2 - 4;
            g.setColor(Theme.LINE); g.fillRoundRect(0, y, getWidth(), 8, 8, 8);
            g.setColor(Theme.BRASS);
            if (part.total()>0) g.fillRoundRect(0,y,Math.round(getWidth()*(float)part.correct()/part.total()),8,8,8);
            g.dispose();
        }
    }
}
