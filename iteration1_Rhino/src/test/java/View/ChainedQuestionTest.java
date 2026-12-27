package View;

import Model.*;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import static org.junit.jupiter.api.Assertions.*;

/**
 * An answer can move the piece onto another question square. The next question must wait until the player has
 * read the result and pressed Continue, also when the same question is drawn again.
 */
@Tag("gui")
class ChainedQuestionTest {

    static final Question FIRST = new Question("1", Difficulty.EASY, "First question?", List.of("a", "b", "c", "d"), 0);
    static final Question SECOND = new Question("2", Difficulty.EASY, "Second question?", List.of("e", "f", "g", "h"), 1);

    /** Records what the player saw and does what a person would: answer, read, Continue. */
    static final class Player {
        final List<String> events = new ArrayList<>();
        MainWindow window;
        Question chained;   // the question the first answer leads to (null: none)
    }

    static List<String> play(Question chained) throws Exception {
        Player p = new Player();
        p.chained = chained;
        GameActions actions = new GameActions() {
            public void newGame() { }
            public void mainMenu() { }
            public void startGame(List<PlayerSpec> players, Difficulty difficulty) { }
            public void roll() { }
            public void selectPiece(int playerId, int pieceId) { }
            public void refreshClock() { }
            public void answerQuestion(String questionId, int answerIndex) {
                p.events.add("answered " + questionId);
                p.window.questionAnswered(true, 0, answerIndex, "Right!");
                Question next = p.chained; p.chained = null;
                if (next != null) p.window.showQuestion(next, this);   // the answer's move reached another question square
            }
        };
        Timer person = new Timer(40, e -> {
            for (Window w : Window.getWindows()) {
                if (!(w instanceof JDialog d) || !d.isShowing() || !"questionDialog".equals(d.getName())) continue;
                JButton cont = (JButton) find(d.getContentPane(), "continueQuestion");
                if (cont.isEnabled() && "Confirm answer".equals(cont.getText())) cont.doClick();   // confirm the picked answer
                else if (cont.isEnabled()) { p.events.add("read result in " + d.getTitle()); cont.doClick(); }
                else { p.events.add("asked in " + d.getTitle()); ((JButton) find(d.getContentPane(), "answer0")).doClick(); }
            }
        });
        FutureTask<Void> run = new FutureTask<>(() -> {
            p.window = new MainWindow(actions);
            person.start();
            p.window.showQuestion(FIRST, actions);   // modal: returns when every question window is closed
            person.stop();
            p.events.add("done");
            p.window.dispose();
            return null;
        });
        SwingUtilities.invokeLater(run);
        run.get(20, java.util.concurrent.TimeUnit.SECONDS);
        return p.events;
    }

    static Component find(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container k) { Component f = find(k, name); if (f != null) return f; }
        }
        return null;
    }

    @Test void theNextQuestionOpensAfterContinue() throws Exception {
        List<String> events = play(SECOND);
        assertEquals(List.of("asked in Question · Easy", "answered 1", "read result in Question · Easy",
            "asked in Question · Easy", "answered 2", "read result in Question · Easy", "done"), events);
    }

    @Test void theSameQuestionDrawnAgainIsStillAsked() throws Exception {
        List<String> events = play(FIRST);
        assertEquals(List.of("asked in Question · Easy", "answered 1", "read result in Question · Easy",
            "asked in Question · Easy", "answered 1", "read result in Question · Easy", "done"), events);
    }
}
