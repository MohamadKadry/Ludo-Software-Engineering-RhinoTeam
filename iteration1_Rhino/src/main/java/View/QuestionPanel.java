package View;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

public final class QuestionPanel extends JPanel {

    private final JTextArea questionText =
            new JTextArea("No active question");

    private final JButton[] answers = new JButton[4];

    private final JLabel feedback =
            Theme.label("Waiting for a question...", 13, false);

    private boolean answered = false;
    private IntConsumer answerHandler;

    public QuestionPanel() {

        super(new BorderLayout(8, 10));

        setOpaque(false);
        setBorder(new EmptyBorder(12, 12, 12, 12));

        JLabel title = Theme.label(
                "Educational Question", 18, true);

        questionText.setEditable(false);
        questionText.setLineWrap(true);
        questionText.setWrapStyleWord(true);
        questionText.setRows(3);
        questionText.setColumns(22);
        questionText.setOpaque(false);
        questionText.setForeground(Theme.TEXT);
        questionText.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 16f));
        title.setForeground(Theme.BRASS_LIGHT);
        feedback.setForeground(Theme.MUTED);

        JPanel header = Theme.column();
        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(questionText);

        add(header, BorderLayout.NORTH);

        JPanel choices = new JPanel(
                new GridLayout(4, 1, 6, 6));

        choices.setOpaque(false);

        for (int i = 0; i < 4; i++) {

            final int index = i;

            answers[i] = Theme.button(
                    "answer" + i,
                    "Answer " + (i + 1));

            answers[i].setEnabled(false);

            answers[i].addActionListener(
                    e -> selectAnswer(index));

            choices.add(answers[i]);
        }

        add(choices, BorderLayout.CENTER);
        add(feedback, BorderLayout.SOUTH);
    }

    public void showQuestion(
            String question,
            List<String> choices,
            IntConsumer handler) {

        if (choices == null || choices.size() != 4) {
            throw new IllegalArgumentException(
                    "Exactly four answers are required.");
        }

        answerHandler = Objects.requireNonNull(handler);
        answered = false;

        questionText.setText(question);
        feedback.setText("Select one answer.");

        for (int i = 0; i < 4; i++) {

            answers[i].setText(choices.get(i));
            answers[i].setToolTipText(choices.get(i));
            answers[i].setEnabled(true);
        }
    }

    private void selectAnswer(int index) {

        if (answered || answerHandler == null) {
            return;
        }

        answered = true;

        for (JButton answer : answers) {
            answer.setEnabled(false);
        }

        feedback.setText("Answer submitted.");

        answerHandler.accept(index);
    }

    public void clearQuestion() {

        answered = false;
        answerHandler = null;

        questionText.setText("No active question");
        feedback.setText("Waiting for a question...");

        for (int i = 0; i < 4; i++) {

            answers[i].setText("Answer " + (i + 1));
            answers[i].setToolTipText(null);
            answers[i].setEnabled(false);
        }
    }
}