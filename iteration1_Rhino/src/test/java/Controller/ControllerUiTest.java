package Controller;

import Model.*;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Callable;
import static org.junit.jupiter.api.Assertions.*;

/** Component integration checks invoke application methods on the EDT, without OS input automation. */
@Tag("gui")
class ControllerUiTest {
    private GameController controller;
    static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> future = new FutureTask<>(action); SwingUtilities.invokeAndWait(future); return future.get();
    }
    static Component find(Container root, String name) {
        for (Component c : root.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container nested) { Component result = find(nested, name); if (result != null) return result; }
        }
        return null;
    }
    Component component(String name) { return find(controller.window(), name); }
    List<PlayerSpec> players() { return List.of(new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE)); }
    @BeforeEach void createWindow() throws Exception {
        edt(() -> { controller = new GameController(() -> () -> 6); controller.show(); controller.newGame(); return null; });
    }
    @AfterEach void closeWindow() throws Exception { if (controller != null) edt(() -> { controller.window().dispose(); return null; }); }
    @Test void invalidSetupStaysOnSetupAndShowsError() throws Exception {
        edt(() -> { controller.startGame(List.of(new PlayerSpec(" ", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE)), Difficulty.EASY);
            assertTrue(((JLabel)component("setupError")).getText().contains("name")); assertTrue(component("startGame").isShowing()); return null; });
    }
    @Test void controllerConnectsRollSelectionAndThirdSixToView() throws Exception {
        edt(() -> {
            controller.startGame(players(), Difficulty.EASY); assertTrue(component("board").isShowing());
            assertTrue(((JLabel)component("currentPlayer")).getText().contains("Maya"));
            assertTrue(component("roll").isEnabled()); assertFalse(component("piece0").isEnabled());
            controller.roll(); assertEquals("6", ((JLabel)component("dieResult")).getText());
            assertFalse(component("roll").isEnabled()); assertTrue(component("piece0").isEnabled());
            controller.selectPiece(1,0); assertFalse(component("roll").isEnabled());
            controller.selectPiece(0,0); assertTrue(component("roll").isEnabled());
            controller.roll(); controller.selectPiece(0,0); controller.roll();
            assertTrue(((JLabel)component("currentPlayer")).getText().contains("Omar"));
            assertTrue(((JTextArea)component("gameStatus")).getText().contains("third")); return null;
        });
    }
    @Test void unavailableDifficultyIsExplainedAndClockIsReadable() throws Exception {
        edt(() -> { controller.startGame(players(), Difficulty.HARD);
            assertTrue(((JLabel)component("setupError")).getText().contains("Easy only"));
            controller.startGame(players(), Difficulty.EASY); controller.refreshClock();
            assertTrue(((JLabel)component("gameClock")).getText().matches("\\d{2}:\\d{2}:\\d{2}")); return null; });
    }
    @Test void setupDisablesInactiveRowsAndCountCanBeChanged() throws Exception {
        edt(() -> { assertFalse(component("playerName2").isEnabled());
            @SuppressWarnings("unchecked") JComboBox<Integer> count = (JComboBox<Integer>)component("playerCount"); count.setSelectedItem(4);
            assertTrue(component("playerName3").isEnabled()); count.setSelectedItem(2); assertFalse(component("playerName3").isEnabled()); return null; });
    }
}
