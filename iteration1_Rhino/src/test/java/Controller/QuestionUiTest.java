package Controller;

import Model.*;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Random;
import static Controller.ControllerUiTest.edt;
import static Controller.ControllerUiTest.find;
import static org.junit.jupiter.api.Assertions.*;

/** Questions through the real window: landing opens the question, answering shows the result, Continue goes on. */
@Tag("gui")
class QuestionUiTest {
    private GameController controller;
    private Timer player;
    private int answered, wrongShown;
    private int reviewed = -1;
    private String lastFeedback = "";

    @BeforeEach void open() throws Exception {
        Random random = new Random(5);
        edt(() -> { controller = new GameController(() -> () -> 1 + random.nextInt(6), f -> () -> 1 + random.nextInt(f), HistoryStore.inMemory());
            controller.window().setAnimated(false);   // the whole game runs in one go, so pieces jump
            controller.show(); return null; });
        // plays the question window like a person: pick an answer, read the result, press Continue
        player = new Timer(30, e -> {
            for (Window w : Window.getWindows()) {
                if (!(w instanceof JDialog d) || !d.isShowing()) continue;
                if ("questionDialog".equals(d.getName())) {
                    JButton cont = (JButton) find(d.getContentPane(), "continueQuestion");
                    if (cont.isEnabled()) {
                        String shown = "";
                        for (Component c : all(d.getContentPane()))
                            if (c instanceof JLabel || c instanceof javax.swing.text.JTextComponent) {
                                String t = (c instanceof JLabel l ? l.getText() : ((javax.swing.text.JTextComponent) c).getText()).replaceAll("<[^>]*>", "");
                                if (t.startsWith("Right!") || t.startsWith("Wrong.")) shown = t;
                            }                        if (!shown.isEmpty()) lastFeedback = shown;
                        if (shown.startsWith("Wrong.")) wrongShown++;
                        cont.doClick();
                    } else {
                        ((JButton) find(d.getContentPane(), "answer" + (answered % 4))).doClick();
                        answered++;
                    }
                } else if ("learningDialog".equals(d.getName())) {
                    try {
                        int total = 0;
                        for (int seat = 0; seat < 2; seat++) {
                            ((JButton) find(d.getContentPane(), "learnPlayer" + seat)).doClick();
                            JLabel label = (JLabel) find(d.getContentPane(), "learnTotal");
                            total += Integer.parseInt(label.getText().split(" ")[2]);
                        }
                        reviewed = total;
                    } finally { d.dispose(); }
                } else d.dispose();   // end-of-match dialog
            }
        });
        player.start();
    }
    @AfterEach void close() throws Exception { player.stop(); edt(() -> { controller.window().dispose(); return null; }); }

    static java.util.List<Component> all(Container c) {
        java.util.List<Component> l = new java.util.ArrayList<>();
        for (Component k : c.getComponents()) { l.add(k); if (k instanceof Container cc) l.addAll(all(cc)); }
        return l;
    }

    @Test void aHardGameWithQuestionsIsPlayedToTheEndThroughTheWindow() throws Exception {
        edt(() -> {
            controller.startGame(List.of(new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("שאדי", PlayerColor.BLUE)), Difficulty.HARD);
            for (int step = 0; step < 40_000 && !controller.snapshot().finished(); step++) {
                GameSnapshot s = controller.snapshot();
                assertNotEquals(TurnPhase.AWAITING_ANSWER, s.phase(), "the window always gets an answer");
                if (s.phase() == TurnPhase.AWAITING_SELECTION) controller.selectPiece(s.currentPlayer(), s.availablePieces().get(0));
                else if (s.phase() == TurnPhase.AWAITING_SURPRISE_TARGET) controller.selectPiece(s.surpriseTargets().get(0).player(), s.surpriseTargets().get(0).piece());
                else controller.roll();
            }
            assertTrue(controller.snapshot().finished(), "the game ends");
            return null;
        });
        assertTrue(answered > 0, "questions were asked");
        edt(() -> {
            JButton review = (JButton) find(controller.window(), "learning");
            assertTrue(review.isShowing());
            var ranking = controller.snapshot().ranking();
            review.doClick();
            assertEquals(answered, reviewed, "each confirmed response appears exactly once");
            assertEquals(ranking, controller.snapshot().ranking());
            controller.adminSetUp("Statistics123".toCharArray(), "Statistics123".toCharArray());
            ((JButton) find(controller.window(), "adminQuestionStatistics")).doClick();
            assertTrue(find(controller.window(), "questionStatisticsPanel").isShowing());
            assertEquals(answered, Integer.parseInt(((JLabel) find(controller.window(), "questionStatsShown")).getText()));
            int correct = Integer.parseInt(((JLabel) find(controller.window(), "questionStatsCorrect")).getText());
            int wrong = Integer.parseInt(((JLabel) find(controller.window(), "questionStatsWrong")).getText());
            int timeouts = Integer.parseInt(((JLabel) find(controller.window(), "questionStatsTimeouts")).getText());
            assertEquals(answered, correct + wrong + timeouts, "each accepted answer is counted exactly once");
            assertEquals(wrongShown, wrong);
            return null;
        });
        assertTrue(wrongShown > 0, "wrong answers were shown");
        assertFalse(lastFeedback.isEmpty(), "the result was shown in the window");
    }
}
