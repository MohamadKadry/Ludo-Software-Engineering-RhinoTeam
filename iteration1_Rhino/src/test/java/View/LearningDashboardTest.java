package View;

import Model.*;
import Model.LearningReport.Attempt;
import java.util.List;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LearningDashboardTest {
    static final List<GameSnapshot.PlayerView> players = List.of(
            new GameSnapshot.PlayerView(0, "Mohamad", PlayerColor.BLUE, List.of()),
            new GameSnapshot.PlayerView(1, "Worod", PlayerColor.YELLOW, List.of()));
    static final Question question = new Question("1", Difficulty.MEDIUM,
            "Which design pattern allows several views to receive updates when the game state changes?",
            List.of("Observer", "Factory Method", "Strategy", "Chain of Responsibility"), 0);
    static final List<Attempt> log = List.of(new Attempt(0, question, 2), new Attempt(0, question, 0),
            new Attempt(0, question, -1), new Attempt(1, question, 0));

    static JButton button(JPanel p, String name) {
        return (JButton) SetupPanelTest.find(p, name);
    }
    static String total(JPanel p) {
        return ((JLabel) SetupPanelTest.find(p, "learnTotal")).getText();
    }

    @Test void timeoutAndWrongAnswerCanBeReviewedWithoutChangingTheScore() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var p = new LearningDashboard(players, log, () -> {});
            assertEquals("1 of 3 correct", total(p));
            button(p, "learnNext").doClick();
            button(p, "learnRetry").doClick();
            assertFalse(button(p, "learnCheck").isEnabled());
            button(p, "answer0").doClick();
            assertTrue(button(p, "learnCheck").isEnabled());
            button(p, "learnCheck").doClick();
            assertFalse(button(p, "learnCheck").isEnabled());
            button(p, "learnBack").doClick();
            assertEquals("1 of 3 correct", total(p));
            button(p, "learnFilter").doClick();
            button(p, "learnNext").doClick();
            assertFalse(button(p, "learnRetry").isVisible());
            button(p, "learnPlayer1").doClick();
            assertEquals("1 of 1 correct", total(p));
        });
    }

    @Test void emptyMatchHasNoPracticeAction() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var p = new LearningDashboard(players, List.of(), () -> {});
            assertNotNull(SetupPanelTest.find(p, "learnEmpty"));
            assertNull(button(p, "learnRetry"));
        });
    }
}
