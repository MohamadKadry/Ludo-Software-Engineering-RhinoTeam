package View;

import Model.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: a timed question that gets no answer is answered wrong for the player, and the window says so. */
@Tag("gui")
class QuestionTimerTest {
    static final Question Q = new Question("7", Difficulty.HARD, "Timed question?", List.of("a", "b", "c", "d"), 2);

    @Test void noAnswerBeforeTheTimeRunsOutCountsAsWrong() throws Exception {
        List<Integer> sent = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        MainWindow[] window = new MainWindow[1];
        GameActions actions = new GameActions() {
            public void newGame() { }
            public void mainMenu() { }
            public void startGame(List<PlayerSpec> players, Difficulty difficulty) { }
            public void roll() { }
            public void selectPiece(int playerId, int pieceId) { }
            public void refreshClock() { }
            public void answerQuestion(String questionId, int answerIndex) {
                sent.add(answerIndex);
                window[0].questionAnswered(answerIndex == Q.correctIndex(), Q.correctIndex(), answerIndex, "Wrong. The piece goes back 3.");
            }
        };
        // A player who never answers: only reads the timer, then presses Continue when the result is shown.
        Timer person = new Timer(100, e -> {
            for (Window w : Window.getWindows()) {
                if (!(w instanceof JDialog d) || !d.isShowing() || !"questionDialog".equals(d.getName())) continue;
                JLabel timer = (JLabel) ChainedQuestionTest.find(d.getContentPane(), "questionTimer");
                if (timer.isVisible() && !seen.contains(timer.getText())) seen.add(timer.getText());
                JButton cont = (JButton) ChainedQuestionTest.find(d.getContentPane(), "continueQuestion");
                if (cont.isEnabled() && "Continue".equals(cont.getText())) {
                    for (Component c : QuestionUiTestHelpers.all(d.getContentPane()))
                        if (c instanceof javax.swing.text.JTextComponent t && t.getText().startsWith("Time's up")) seen.add("result: " + t.getText());
                    cont.doClick();
                }
            }
        });
        FutureTask<Void> run = new FutureTask<>(() -> {
            window[0] = new MainWindow(actions);
            person.start();
            window[0].showQuestion(Q, actions, 2);   // two seconds instead of thirty, so the test is quick
            person.stop();
            window[0].dispose();
            return null;
        });
        SwingUtilities.invokeLater(run);
        run.get(20, TimeUnit.SECONDS);

        assertEquals(1, sent.size(), "exactly one answer is sent for the player");
        assertNotEquals(Q.correctIndex(), sent.get(0), "and it is a wrong one");
        assertTrue(seen.contains("Time left  0:02"), "the countdown is shown: " + seen);
        assertTrue(seen.stream().anyMatch(s -> s.startsWith("result: Time's up! Wrong.")), "the window says the time ran out: " + seen);
    }

    @Test void pauseStopsTheQuestionTimerAndHidesTheQuestion() throws Exception {
        List<Integer> sent = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        MainWindow[] window = new MainWindow[1];
        boolean[] paused = {false};
        GameActions actions = new GameActions() {
            public void newGame() { }
            public void mainMenu() { }
            public void startGame(List<PlayerSpec> players, Difficulty difficulty) { }
            public void roll() { }
            public void selectPiece(int playerId, int pieceId) { }
            public void refreshClock() { }
            public boolean paused() { return paused[0]; }
            public void setPaused(boolean on) { paused[0] = on; window[0].showPaused(on); }
            public void answerQuestion(String questionId, int answerIndex) {
                sent.add(answerIndex);
                window[0].questionAnswered(false, Q.correctIndex(), answerIndex, "Wrong. The piece goes back 3.");
            }
        };
        long[] pausedAt = {0};
        Timer person = new Timer(100, e -> {
            for (Window w : Window.getWindows()) {
                if (!(w instanceof JDialog d) || !d.isShowing() || !"questionDialog".equals(d.getName())) continue;
                JButton pause = (JButton) ChainedQuestionTest.find(d.getContentPane(), "pauseQuestion");
                if (pausedAt[0] == 0) { pause.doClick(); pausedAt[0] = System.currentTimeMillis(); }   // pause at once
                if (paused[0]) {
                    if (ChainedQuestionTest.find(d.getContentPane(), "questionPaused") != null
                            && ChainedQuestionTest.find(d.getContentPane(), "answer0") == null) seen.add("hidden");
                    if (System.currentTimeMillis() - pausedAt[0] > 3000) { seen.add("sent while paused: " + sent.size()); pause.doClick(); }
                }
                JButton cont = (JButton) ChainedQuestionTest.find(d.getContentPane(), "continueQuestion");
                if (!paused[0] && cont.isEnabled() && "Continue".equals(cont.getText())) cont.doClick();
            }
        });
        FutureTask<Void> run = new FutureTask<>(() -> {
            window[0] = new MainWindow(actions);
            person.start();
            window[0].showQuestion(Q, actions, 2);   // 2 seconds, but paused for 3
            person.stop();
            window[0].dispose();
            return null;
        });
        SwingUtilities.invokeLater(run);
        run.get(20, TimeUnit.SECONDS);
        assertTrue(seen.contains("hidden"), "the question is hidden while paused: " + seen);
        assertTrue(seen.contains("sent while paused: 0"), "the time did not run out during the pause: " + seen);
        assertEquals(1, sent.size(), "after Resume the timer went on and ran out");
    }
}

final class QuestionUiTestHelpers {
    private QuestionUiTestHelpers() { }
    static List<Component> all(Container c) {
        List<Component> l = new ArrayList<>();
        for (Component k : c.getComponents()) { l.add(k); if (k instanceof Container cc) l.addAll(all(cc)); }
        return l;
    }
}
