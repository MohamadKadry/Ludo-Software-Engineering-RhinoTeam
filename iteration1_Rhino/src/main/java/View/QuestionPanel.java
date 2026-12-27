package View;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Objects;
import java.util.function.IntConsumer;

public final class QuestionPanel extends JPanel {

    private final JTextArea questionText = new JTextArea("No active question");
    private final JLabel title;

    private final JButton[] answers = new JButton[4];

    private final JTextArea feedback = new JTextArea("Waiting for a question...");
    private boolean answered = false;
    private IntConsumer answerHandler;
    /** The answer the player clicked but has not confirmed yet (-1: none). */
    private int chosen = -1;
    private IntConsumer choiceListener = i -> { };

    public QuestionPanel() {

        super(new BorderLayout(8, 10));

        setOpaque(false);
        setBorder(new EmptyBorder(12, 12, 12, 12));

        title = Theme.label(
                "Educational Question", 18, true);

        questionText.setEditable(false);
        questionText.setFocusable(false);
        questionText.setLineWrap(true);
        questionText.setWrapStyleWord(true);
        questionText.setRows(3);
        questionText.setColumns(22);
        questionText.setOpaque(false);
        questionText.setForeground(Theme.TEXT);
        questionText.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 16f));
        title.setForeground(Theme.BRASS_LIGHT);
        feedback.setEditable(false);
        feedback.setFocusable(false);
        feedback.setLineWrap(true);
        feedback.setWrapStyleWord(true);
        feedback.setOpaque(false);
        feedback.setRows(3);
        feedback.setFont(Fonts.ui(Fonts.Weight.MEDIUM, 13f));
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

        JScrollPane feedbackScroll = new JScrollPane(feedback);

        feedbackScroll.setBorder(null);
        feedbackScroll.setOpaque(false);
        feedbackScroll.getViewport().setOpaque(false);

        feedbackScroll.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        feedbackScroll.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);

        add(feedbackScroll, BorderLayout.SOUTH);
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
        chosen = -1;

        questionText.setText(question);
        // Take the colours of the current mode: this panel is outside any window while the mode is switched.
        questionText.setForeground(Theme.TEXT);
        title.setForeground(Theme.BRASS_LIGHT);
        feedback.setText("Select one answer, then press Confirm answer.");
        feedback.setForeground(Theme.MUTED);

        for (int i = 0; i < 4; i++) {

            answers[i].setText(choices.get(i));
            answers[i].setToolTipText(choices.get(i));
            answers[i].putClientProperty("rhino.selected", false);
            answers[i].setEnabled(true);
        }
    }

    /** Called with the answer index each time the player picks (or changes) an answer, before confirming. */
    public void setChoiceListener(IntConsumer listener) {
        choiceListener = listener == null ? i -> { } : listener;
    }

    /**
     * Clicking an answer only marks it. Nothing is sent and no result is shown until the player
     * confirms, so a mis-click can still be changed.
     */
    private void selectAnswer(int index) {

        if (answered || answerHandler == null) {
            return;
        }

        chosen = index;
        for (int i = 0; i < answers.length; i++) {
            answers[i].putClientProperty("rhino.selected", i == index);
            answers[i].repaint();
        }
        feedback.setText("Your choice: " + answers[index].getToolTipText()
                + "\nPress Confirm answer to submit it, or pick another answer.");
        feedback.setCaretPosition(0);
        feedback.setForeground(Theme.MUTED);
        choiceListener.accept(index);
    }

    /** True once an answer has been picked (it may still be changed until it is confirmed). */
    public boolean hasChoice() { return chosen >= 0 && !answered; }

    /** True once the chosen answer has been confirmed and sent. */
    public boolean isAnswered() { return answered; }

    /**
     * Time ran out: the answers lock and {@code wrongIndex} is sent, so the game treats it exactly
     * like a wrong answer. A picked but unconfirmed answer does not count.
     */
    public void timeUp(int wrongIndex) {

        if (answered || answerHandler == null) {
            return;
        }

        chosen = -1;
        answered = true;

        for (JButton answer : answers) {
            answer.putClientProperty("rhino.selected", false);
            answer.setEnabled(false);
        }

        feedback.setText("Time's up.");

        answerHandler.accept(wrongIndex);
    }

    /** Sends the chosen answer. Does nothing if no answer is chosen or it was already sent. */
    public void confirmChoice() {

        if (answered || answerHandler == null || chosen < 0) {
            return;
        }

        answered = true;

        for (JButton answer : answers) {
            answer.setEnabled(false);
        }

        feedback.setText("Answer submitted.");

        answerHandler.accept(chosen);
    }

    /**
     * After the answer: lights the right answer (and labels a wrong choice) and
     * explains the effect.
     */
    public void showResult(boolean correct, int correctIndex, int chosen, String message) {
        for (int i = 0; i < answers.length; i++) {
            String text = answers[i].getToolTipText() == null ? answers[i].getText() : answers[i].getToolTipText();
            boolean right = i == correctIndex;
            answers[i].putClientProperty("rhino.selected", right);
            answers[i].setEnabled(right); // the right answer stays lit; clicks are ignored once answered
            answers[i].setText(right ? "Right answer:  " + text : i == chosen ? "Your answer:  " + text : text);
            answers[i].repaint();
        }
        feedback.setText(message);
        feedback.setCaretPosition(0);
        feedback.setForeground(correct ? Theme.OK : Theme.ERROR);
    }

    public void clearQuestion() {

        answered = false;
        answerHandler = null;
        chosen = -1;

        questionText.setText("No active question");
        feedback.setText("Waiting for a question...");
        feedback.setForeground(Theme.MUTED);

        for (int i = 0; i < 4; i++) {

            answers[i].setText("Answer " + (i + 1));
            answers[i].setToolTipText(null);
            answers[i].putClientProperty("rhino.selected", false);
            answers[i].setEnabled(false);
        }
    }
}