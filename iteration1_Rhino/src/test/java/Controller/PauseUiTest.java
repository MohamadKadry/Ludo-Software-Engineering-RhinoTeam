package Controller;

import Model.*;
import org.junit.jupiter.api.*;

import javax.swing.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: the Pause button freezes the game until Resume. */
@Tag("gui")
class PauseUiTest {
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

    @Test void pauseLocksTheGameAndResumeUnlocksIt() throws Exception {
        ControllerUiTest.edt(() -> {
            JButton roll = in("roll"), pause = in("pauseToggle");
            assertTrue(roll.isEnabled());
            pause.doClick();
            assertTrue(controller.paused());
            assertEquals("Resume", pause.getText());
            assertFalse(roll.isEnabled(), "Roll die is locked while paused");
            controller.roll();
            assertEquals(0, controller.snapshot().lastRoll(), "a roll during the pause is ignored");
            pause.doClick();
            assertFalse(controller.paused());
            assertEquals("Pause", pause.getText());
            assertTrue(roll.isEnabled(), "Resume gives the controls back");
            controller.roll();
            assertEquals(6, controller.snapshot().lastRoll());
            return null;
        });
    }

    @Test void resumeRestoresOnlyThePiecesThatCouldMove() throws Exception {
        ControllerUiTest.edt(() -> {
            controller.roll();   // a six: the pieces in the castle may come out
            boolean[] before = new boolean[4];
            for (int i = 0; i < 4; i++) before[i] = ((JButton) in("piece" + i)).isEnabled();
            controller.setPaused(true);
            for (int i = 0; i < 4; i++) assertFalse(((JButton) in("piece" + i)).isEnabled());
            controller.selectPiece(0, 0);
            assertEquals(TurnPhase.AWAITING_SELECTION, controller.snapshot().phase(), "no move while paused");
            controller.setPaused(false);
            for (int i = 0; i < 4; i++) assertEquals(before[i], ((JButton) in("piece" + i)).isEnabled());
            return null;
        });
    }

    @Test void aNewGameNeverStartsPaused() throws Exception {
        ControllerUiTest.edt(() -> {
            controller.setPaused(true);
            controller.startGame(List.of(new PlayerSpec("Worod", PlayerColor.YELLOW), new PlayerSpec("Ayat", PlayerColor.BLUE)), Difficulty.EASY);
            assertFalse(controller.paused());
            assertEquals("Pause", ((JButton) in("pauseToggle")).getText());
            assertTrue(((JButton) in("roll")).isEnabled());
            return null;
        });
    }
}
