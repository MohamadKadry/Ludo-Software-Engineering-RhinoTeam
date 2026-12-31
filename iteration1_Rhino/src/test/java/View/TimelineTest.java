package View;

import Model.*;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TimelineTest {
    private TurnManager game(Die die) {
        var state = GameFactory.create(List.of(new PlayerSpec("Rina", PlayerColor.GREEN),
                new PlayerSpec("Amir", PlayerColor.RED)), Difficulty.EASY, new Random(9));
        return new TurnManager(state, die, new MovementService(), new GameClock());
    }

    @Test void recordsOnlyAcceptedStepsAndSearchesNewestFirst() {
        var turns = game(() -> 6);
        assertFalse(turns.selectPiece(0,0).accepted());
        assertTrue(turns.roll().accepted());
        assertTrue(turns.selectPiece(0,0).accepted());
        var log = turns.timeline();
        assertEquals(List.of("Start","Roll","Move"), log.stream().map(TurnManager.Event::action).toList());
        assertThrows(UnsupportedOperationException.class, log::clear);
        String rows = TimelineDialog.render(log, "RINA");
        assertTrue(rows.indexOf("Move") >= 0 && rows.indexOf("Move") < rows.indexOf("Start"));
        assertEquals("No matching events.", TimelineDialog.render(log, "missing"));
    }

    @Test void twoReleasesRecordABlock() {
        var turns = game(() -> 6);
        for (int piece = 0; piece < 2; piece++) {
            assertTrue(turns.roll().accepted());
            assertTrue(turns.selectPiece(0, piece).accepted());
        }
        assertTrue(TimelineDialog.render(turns.timeline(), "double block").contains("pieces 1 and 2"));
    }

    @Test void timelineRemainsReachableAtSmallWindowSize() throws Exception {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            GamePanel panel = new GamePanel(new SetupPanelTest.RecordingActions());
            panel.setSize(900, 610);
            var turns = game(() -> 6);
            turns.roll();
            panel.display(turns.snapshot());
            layout(panel);
            var button = SetupPanelTest.find(panel, "timeline");
            var bounds = javax.swing.SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), panel);
            assertTrue(bounds.height > 0 && panel.contains(bounds.x, bounds.y + bounds.height - 1));
        });
    }

    private static void layout(java.awt.Container root) {
        root.doLayout();
        for (var c : root.getComponents()) if (c instanceof java.awt.Container child) layout(child);
    }

    @Test void boundedAndIsolated() {
        var turns = game(() -> 1);
        for (int i = 0; i < 260; i++) assertTrue(turns.roll().accepted());
        assertEquals(250, turns.timeline().size());
        assertEquals(1, game(() -> 1).timeline().size());
    }
}
