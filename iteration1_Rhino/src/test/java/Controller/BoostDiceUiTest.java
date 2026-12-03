package Controller;

import Model.*;
import View.DiceView;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** The game screen shows the Boost / UltraBoost die only where the level uses it. */
@Tag("gui")
class BoostDiceUiTest {
    private GameController controller;
    private JComponent component(String name) { return (JComponent) ControllerUiTest.find(controller.window(), name); }
    private List<PlayerSpec> players() { return List.of(new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE)); }
    @BeforeEach void open() throws Exception {
        ControllerUiTest.edt(() -> { controller = new GameController(() -> () -> 4, faces -> () -> faces == 3 ? 3 : 4);
            controller.show(); controller.newGame(); return null; });
    }
    @AfterEach void close() throws Exception { ControllerUiTest.edt(() -> { controller.window().dispose(); return null; }); }

    @Test void easyHidesTheBoostDie() throws Exception {
        ControllerUiTest.edt(() -> { controller.startGame(players(), Difficulty.EASY);
            assertFalse(component("boostRow").isShowing()); return null; });
    }
    @Test void mediumShowsBoostAndTheMultipliedResult() throws Exception {
        ControllerUiTest.edt(() -> { controller.startGame(players(), Difficulty.MEDIUM);
            assertTrue(component("boostRow").isShowing());
            assertTrue(component("boostDie").isShowing()); assertFalse(component("ultraBoostDie").isShowing());
            assertEquals("Not rolled yet", ((JLabel) component("boostTotal")).getText());
            controller.roll();
            assertEquals("4", ((JLabel) component("dieResult")).getText());
            assertEquals(3, ((DiceView) component("boostDie")).value());
            assertEquals("×2", ((JLabel) component("boostDieResult")).getText());
            assertEquals("4 × 2 = 8 steps", ((JLabel) component("boostTotal")).getText()); return null; });
    }
    @Test void hardShowsUltraBoost() throws Exception {
        ControllerUiTest.edt(() -> { controller.startGame(players(), Difficulty.HARD);
            assertTrue(component("ultraBoostDie").isShowing()); assertFalse(component("boostDie").isShowing());
            controller.roll();
            assertEquals(4, ((DiceView) component("ultraBoostDie")).value());
            assertEquals("4 × 3 = 12 steps", ((JLabel) component("boostTotal")).getText());
            assertTrue(((JTextArea) component("gameStatus")).getText().contains("UltraBoost 4"));
            return null; });
    }
}
