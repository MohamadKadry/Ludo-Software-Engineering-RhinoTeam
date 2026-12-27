package Controller;

import Model.*;
import org.junit.jupiter.api.*;

import javax.swing.*;
import java.awt.Window;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: the Exit button on the board asks "Are you sure?" and goes back to the main menu. */
@Tag("gui")
class ExitGameUiTest {
    private GameController controller;

    @BeforeEach void start() throws Exception {
        ControllerUiTest.edt(() -> {
            controller = new GameController(() -> () -> 6); controller.show();
            controller.startGame(List.of(new PlayerSpec("Worod", PlayerColor.YELLOW), new PlayerSpec("Ayat", PlayerColor.BLUE)), Difficulty.EASY);
            return null;
        });
    }
    @AfterEach void close() throws Exception { ControllerUiTest.edt(() -> { controller.window().dispose(); return null; }); }

    private <T> T in(String name) { @SuppressWarnings("unchecked") T c = (T) ControllerUiTest.find(controller.window(), name); return c; }

    /** Clicks Exit and answers the "Exit game" dialog with option 0 (Keep playing) or 1 (Exit). */
    private boolean[] clickExitAndAnswer(int option) throws Exception {
        boolean[] asked = {false};
        Timer answer = new Timer(50, e -> {
            for (Window w : Window.getWindows())
                if (w instanceof JDialog d && d.isShowing() && "dialog_Exit_game".equals(d.getName())) {
                    asked[0] = true;
                    ((JButton) ControllerUiTest.find(d.getContentPane(), "dialogOption" + option)).doClick();
                }
        });
        answer.start();
        try { ControllerUiTest.edt(() -> { ((JButton) in("exitGame")).doClick(); return null; }); }
        finally { answer.stop(); }
        return asked;
    }

    @Test void exitDuringSelectionResumesBeforeTheRoll() throws Exception {
        ControllerUiTest.edt(() -> {
            controller.roll();
            assertEquals(TurnPhase.AWAITING_SELECTION, controller.snapshot().phase());
            return null;
        });
        assertTrue(clickExitAndAnswer(1)[0]);
        ControllerUiTest.edt(() -> {
            controller.continueGame();
            assertEquals(TurnPhase.READY_TO_ROLL, controller.snapshot().phase());
            assertEquals(0, controller.snapshot().consecutiveSixes());
            return null;
        });
    }

    @Test void keepSavedGameCancelsReplacement() throws Exception {
        clickExitAndAnswer(1);
        String summary = controller.savedGameSummary();
        boolean[] prompted = {false};
        Timer cancel = new Timer(50, e -> {
            for (Window w : Window.getWindows())
                if (w instanceof JDialog d && d.isShowing() && "dialog_New_game".equals(d.getName())) {
                    prompted[0] = true;
                    ((JButton) ControllerUiTest.find(d.getContentPane(), "dialogOption0")).doClick();
                }
        });
        cancel.start();
        try { ControllerUiTest.edt(() -> { controller.newGame(); return null; }); }
        finally { cancel.stop(); }
        assertTrue(prompted[0]);
        assertNotNull(summary);
        assertEquals(summary, controller.savedGameSummary());
    }

    @Test void theBoardHasExitInsteadOfNewGame() throws Exception {
        ControllerUiTest.edt(() -> {
            JButton exit = in("exitGame");
            assertNotNull(exit); assertEquals("Exit", exit.getText()); assertTrue(exit.isShowing());
            assertNull(in("newGameFromBoard"), "the board no longer has a New game button");
            return null;
        });
    }

    @Test void keepPlayingStaysInTheGame() throws Exception {
        assertTrue(clickExitAndAnswer(0)[0], "Exit asks first");
        ControllerUiTest.edt(() -> {
            assertNotNull(controller.snapshot(), "the game goes on");
            assertTrue(((JButton) in("roll")).isShowing());
            assertFalse(controller.paused(), "the clock runs again");
            controller.roll();
            assertEquals(6, controller.snapshot().lastRoll());
            return null;
        });
    }

    @Test void exitGoesToTheMainMenuAndKeepsTheSavedGame() throws Exception {
        assertTrue(clickExitAndAnswer(1)[0], "Exit asks first");
        ControllerUiTest.edt(() -> {
            assertNull(controller.snapshot(), "the game was left");
            assertFalse(((JButton) in("roll")).isShowing(), "the board is no longer shown");
            assertTrue(in("continueGame") instanceof java.awt.Component c && c.isShowing(), "main menu with Continue saved game");
            assertTrue(controller.hasSavedGame());
            return null;
        });
    }
}
