package Controller;

import Model.*;
import org.junit.jupiter.api.*;
import javax.swing.*;
import java.awt.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import static Controller.ControllerUiTest.edt;
import static Controller.ControllerUiTest.find;
import static org.junit.jupiter.api.Assertions.*;

/** The home button opens the history, and a game that is played to the end is saved there. */
@Tag("gui")
class HistoryUiTest {
    private GameController controller;
    private HistoryStore store;
    private Timer closeDialogs;
    Component component(String name) { return find(controller.window(), name); }
    @BeforeEach void open() throws Exception {
        store = HistoryStore.inMemory();
        Random random = new Random(11);
        edt(() -> { controller = new GameController(() -> () -> 1 + random.nextInt(6), RandomDie::new, store); controller.show(); return null; });
        // the end-of-match dialog is modal: close it as soon as it appears
        closeDialogs = new Timer(50, e -> { for (Window w : Window.getWindows()) if (w instanceof JDialog d && d.isShowing()) d.dispose(); });
        closeDialogs.start();
    }
    @AfterEach void close() throws Exception { closeDialogs.stop(); edt(() -> { controller.window().dispose(); return null; }); }

    @Test void emptyHistoryShowsTheEmptyState() throws Exception {
        edt(() -> {
            JButton history = (JButton) component("history");
            assertTrue(history.isEnabled());
            history.doClick();
            assertTrue(component("historyPanel").isShowing());
            assertTrue(component("historyNewGame").isShowing());
            assertFalse(component("historyTable").isShowing());
            ((JButton) component("historyBack")).doClick();
            assertTrue(component("newGame").isShowing());
            return null;
        });
    }
    @Test void savedGamesAreListedNewestFirst() throws Exception {
        store.save(new GameRecord(1, Difficulty.EASY, LocalDateTime.of(2026, 12, 1, 10, 0), List.of("Maya", "Omar"), 600));
        store.save(new GameRecord(1, Difficulty.HARD, LocalDateTime.of(2026, 12, 2, 18, 30), List.of("Mor", "Noy", "Safa", "Muhammed"), 3904));
        edt(() -> {
            controller.history();
            JTable table = (JTable) component("historyTable");
            assertTrue(table.isShowing());
            assertEquals(2, table.getRowCount());
            assertEquals("#2", table.getValueAt(0, 0));
            assertEquals("Mor", table.getValueAt(0, 4));
            assertEquals("Hard", table.getValueAt(0, 3));
            assertEquals("01:05:04", table.getValueAt(0, 8));
            assertEquals("", table.getValueAt(1, 6));   // a two-player game has no third place
            return null;
        });
    }
    @Test void aGamePlayedToTheEndIsSavedOnce() throws Exception {
        edt(() -> {
            controller.startGame(List.of(new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE)), Difficulty.EASY);
            for (int step = 0; step < 20_000 && !controller.snapshot().finished(); step++) {
                GameSnapshot s = controller.snapshot();
                if (s.phase() == TurnPhase.AWAITING_SELECTION) controller.selectPiece(s.currentPlayer(), s.availablePieces().get(0));
                else if (s.phase() == TurnPhase.AWAITING_SURPRISE_TARGET) controller.selectPiece(s.surpriseTargets().get(0).player(), s.surpriseTargets().get(0).piece());
                else controller.roll();
            }
            assertTrue(controller.snapshot().finished(), "the game should end");
            controller.roll(); controller.roll();   // more input after the end must not save again
            return null;
        });
        List<GameRecord> saved = store.load();
        assertEquals(1, saved.size());
        GameRecord g = saved.get(0);
        assertEquals(Difficulty.EASY, g.difficulty());
        assertEquals(2, g.placings().size());
        assertTrue(g.placings().containsAll(List.of("Maya", "Omar")));
        assertEquals(controller.snapshot().elapsedSeconds(), g.durationSeconds());
    }
}
