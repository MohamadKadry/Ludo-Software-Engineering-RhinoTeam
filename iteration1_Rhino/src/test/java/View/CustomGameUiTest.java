package View;

import Controller.GameController;
import Model.*;
import org.junit.jupiter.api.*;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: "Your own rules" - the Custom token on the new game screen and its rules screen. */
@Tag("gui")
class CustomGameUiTest {
    private GameController controller;

    static <T> T edt(Callable<T> action) throws Exception { FutureTask<T> f = new FutureTask<>(action); SwingUtilities.invokeAndWait(f); return f.get(); }
    private <T> T in(String name) { @SuppressWarnings("unchecked") T c = (T) QuestionConfirmTest.find(controller.window().getContentPane(), name); return c; }
    private void click(String name) { AbstractButton b = in(name); assertNotNull(b, name); b.doClick(); }

    @BeforeEach void open() throws Exception {
        edt(() -> { controller = new GameController(() -> () -> 4, faces -> () -> faces); controller.show(); controller.newGame(); return null; });
    }
    @AfterEach void close() throws Exception { edt(() -> { controller.window().dispose(); return null; }); }

    @Test void theCustomTokenOpensTheRulesScreen() throws Exception {
        edt(() -> {
            JComponent token = in("difficultyCustom");
            assertNotNull(token, "a fourth token next to Easy, Medium and Hard");
            click("difficultyCustom");
            assertTrue(((JComponent) in("customApply")).isShowing(), "the rules screen is shown");
            for (String name : new String[]{"customBoardEasy", "customBoardMedium", "customBoardHard", "customDiceSTANDARD", "customDiceBOOST",
                    "customDiceULTRABOOST", "customDiceBOOST_ULTRA", "customEasyQuestions", "customMediumQuestions", "customHardQuestions",
                    "customSurprises", "customTimerOn", "customTimerSeconds"})
                assertNotNull(in(name), name);
            assertEquals(GameSettings.customDefault(), controller.window().customPanel().settings(), "it starts from a sensible example");
            return null;
        });
    }

    @Test void theStepperStopsAtZeroAndThree() throws Exception {
        edt(() -> {
            click("difficultyCustom");
            for (int i = 0; i < 5; i++) click("customHardQuestionsPlus");
            assertEquals("3", ((JLabel) in("customHardQuestionsValue")).getText());
            assertFalse(((JButton) in("customHardQuestionsPlus")).isEnabled(), "no more than 3");
            for (int i = 0; i < 5; i++) click("customHardQuestionsMinus");
            assertEquals("0", ((JLabel) in("customHardQuestionsValue")).getText());
            assertFalse(((JButton) in("customHardQuestionsMinus")).isEnabled(), "not below 0");
            return null;
        });
    }

    @Test void theTimerIsOffOr30To60Seconds() throws Exception {
        edt(() -> {
            click("difficultyCustom");
            JSlider seconds = in("customTimerSeconds");
            assertEquals(30, seconds.getMinimum()); assertEquals(60, seconds.getMaximum());
            seconds.setValue(37);
            assertEquals(37, controller.window().customPanel().settings().questionSeconds(), "any value from 30 to 60");
            assertEquals("37 s", ((JLabel) in("customTimerValue")).getText());
            click("customTimerOn");
            assertEquals(0, controller.window().customPanel().settings().questionSeconds(), "switched off: no time limit");
            assertEquals("Off", ((JLabel) in("customTimerValue")).getText());
            assertFalse(seconds.isEnabled());
            click("customTimerOn");
            for (Difficulty d : Difficulty.values()) for (int i = 0; i < 3; i++) click("custom" + d + "QuestionsMinus");
            assertFalse(seconds.isEnabled(), "without question squares there is nothing to time");
            assertTrue(((JLabel) in("customTimerNote")).getText().contains("Add a question square"));
            return null;
        });
    }

    @Test void cancelKeepsTheLevelThatWasChosen() throws Exception {
        edt(() -> {
            click("difficultyHard");
            click("difficultyCustom");
            click("customBoardEasy");
            click("customCancel");
            assertTrue(((JComponent) in("startGame")).isShowing(), "back on the new game screen");
            assertFalse(controller.window().setupPanel().customChosen());
            assertFalse(((JComponent) in("editCustomRules")).isVisible());
            click("startGame");
            assertEquals(19, controller.window().gamePanel().boardSnapshotSize(), "the Hard board is played");
            return null;
        });
    }

    @Test void aCustomGameIsPlayedWithTheChosenRules() throws Exception {
        edt(() -> {
            click("difficultyCustom");
            click("customBoardEasy");
            click("customDiceBOOST_ULTRA");
            click("customEasyQuestionsPlus"); click("customEasyQuestionsPlus");      // 3 easy
            click("customMediumQuestionsMinus");                                      // 0 medium
            click("customSurprisesPlus"); click("customSurprisesPlus");              // 3 surprises
            ((JSlider) in("customTimerSeconds")).setValue(50);
            assertEquals("Easy board  ·  4 questions  ·  3 surprises  ·  50 s timer  ·  Boost + UltraBoost dice",
                ((JLabel) in("customSummary")).getText());
            click("customApply");

            assertTrue(((JComponent) in("startGame")).isShowing(), "back on the new game screen");
            assertTrue(controller.window().setupPanel().customChosen());
            assertTrue(((JComponent) in("editCustomRules")).isVisible(), "the rules can be changed again");
            assertTrue(((JComponent) in("difficultyCustom")).getClientProperty("rhino.selected") == Boolean.TRUE);
            click("startGame");

            Board board = controller.window().gamePanel().lastBoard();
            assertEquals(52, board.route().size(), "the Easy board");
            assertEquals(3, board.route().stream().filter(s -> s.type() == SquareType.QUESTION && s.questionDifficulty() == Difficulty.EASY).count());
            assertEquals(0, board.route().stream().filter(s -> s.type() == SquareType.QUESTION && s.questionDifficulty() == Difficulty.MEDIUM).count());
            assertEquals(1, board.route().stream().filter(s -> s.type() == SquareType.QUESTION && s.questionDifficulty() == Difficulty.HARD).count());
            assertEquals(3, board.route().stream().filter(s -> s.type() == SquareType.SURPRISE).count());
            assertEquals("CUSTOM", ((JLabel) controller.window().gamePanel().levelLabel()).getText());

            controller.roll();   // 4, Boost 3, UltraBoost 6
            assertEquals("4 × (2+5) = 28", ((JLabel) in("boostTotal")).getText());
            assertTrue(((JComponent) in("boostDie")).isVisible() && ((JComponent) in("ultraBoostDie")).isVisible(), "both extra dice are shown");
            return null;
        });
    }

    @Test void editRulesOpensTheLastRules() throws Exception {
        edt(() -> {
            click("difficultyCustom");
            click("customBoardHard"); click("customDiceSTANDARD");
            click("customApply");
            click("editCustomRules");
            GameSettings shown = controller.window().customPanel().settings();
            assertEquals(Difficulty.HARD, shown.board()); assertEquals(DiceKind.STANDARD, shown.dice());
            click("customBack");
            assertTrue(controller.window().setupPanel().customChosen(), "Back keeps the rules chosen before");
            click("difficultyEasy");
            assertFalse(controller.window().setupPanel().customChosen(), "a level can be chosen again");
            return null;
        });
    }
}
