package View;

import Model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: the "How to play" tutorial, one set of steps per level. */
class TutorialTest {
    private TutorialPanel tutorial;
    private int newGames;

    @BeforeEach void open() {
        GameActions actions = new GameActions() {
            public void newGame() { newGames++; }
            public void mainMenu() { }
            public void startGame(List<PlayerSpec> players, Difficulty difficulty) { }
            public void roll() { }
            public void selectPiece(int playerId, int pieceId) { }
            public void refreshClock() { }
            public void answerQuestion(String questionId, int answerIndex) { }
        };
        tutorial = new TutorialPanel(actions);
    }

    private JButton button(String name) { return (JButton) QuestionConfirmTest.find(tutorial, name); }
    private String text(String name) {
        Component c = QuestionConfirmTest.find(tutorial, name);
        return c instanceof JLabel l ? l.getText() : ((javax.swing.text.JTextComponent) c).getText();
    }

    @Test void mainMenuTextIsNotCutOff() {
        JButton menu = button("tutorialMenu");
        int text = menu.getFontMetrics(menu.getFont()).stringWidth(menu.getText());
        assertTrue(menu.getPreferredSize().width >= text + 32, "\"Main menu\" fits in its button, not \"Main me...\"");
    }

    @Test void everyLevelHasItsOwnSteps() {
        for (Difficulty d : Difficulty.values()) {
            List<TutorialPanel.Step> steps = TutorialPanel.steps(d);
            assertTrue(steps.size() >= 4, d + " has a real tutorial");
            for (TutorialPanel.Step s : steps) { assertFalse(s.title().isBlank()); assertFalse(s.body().isBlank()); assertNotNull(s.art()); }
        }
        assertNotEquals(TutorialPanel.steps(Difficulty.MEDIUM).get(0).title(), TutorialPanel.steps(Difficulty.HARD).get(0).title());
    }

    @Test void theTutorialMatchesTheGameRules() {
        String medium = String.join(" ", TutorialPanel.steps(Difficulty.MEDIUM).stream().map(TutorialPanel.Step::body).toList());
        String hard = String.join(" ", TutorialPanel.steps(Difficulty.HARD).stream().map(TutorialPanel.Step::body).toList());
        assertTrue(medium.contains(Difficulty.MEDIUM.questionSeconds() + " seconds"), "Medium names its question time");
        assertTrue(hard.contains(Difficulty.HARD.questionSeconds() + " seconds"), "Hard names its question time");
        assertTrue(medium.contains("1 to " + DiceKind.BOOST.boostFaces()), "the Boost die faces");
        assertTrue(hard.contains("1 to " + DiceKind.ULTRABOOST.boostFaces()), "the UltraBoost die faces");
        for (SurpriseOutcome o : SurpriseOutcome.values()) assertTrue(medium.contains("(" + o.percent() + "%)"), "surprise chance " + o);
    }

    @Test void nextAndBackWalkThroughTheSteps() {
        assertEquals(0, tutorial.index());
        assertFalse(button("tutorialBack").isEnabled(), "no Back on the first step");
        button("tutorialNext").doClick();
        assertEquals(1, tutorial.index());
        assertTrue(text("tutorialCounter").contains("STEP 2 OF " + TutorialPanel.steps(Difficulty.EASY).size()));
        assertEquals(TutorialPanel.steps(Difficulty.EASY).get(1).title(), text("tutorialTitle"));
        button("tutorialBack").doClick();
        assertEquals(0, tutorial.index());
    }

    @Test void choosingALevelStartsItsTutorialFromTheFirstStep() {
        button("tutorialNext").doClick();
        button("tutorialHard").doClick();
        assertEquals(Difficulty.HARD, tutorial.level());
        assertEquals(0, tutorial.index());
        assertEquals(Boolean.TRUE, button("tutorialHard").getClientProperty("rhino.selected"));
        assertEquals(Boolean.FALSE, button("tutorialEasy").getClientProperty("rhino.selected"));
        assertEquals(TutorialPanel.steps(Difficulty.HARD).get(0).body(), text("tutorialBody"));
    }

    @Test void theLastStepStartsAGame() {
        int n = TutorialPanel.steps(Difficulty.MEDIUM).size();
        button("tutorialMedium").doClick();
        for (int i = 1; i < n; i++) button("tutorialNext").doClick();
        assertEquals("Start a game", button("tutorialNext").getText());
        assertEquals(0, newGames);
        button("tutorialNext").doClick();
        assertEquals(1, newGames, "the last button opens a new game");
    }
}
