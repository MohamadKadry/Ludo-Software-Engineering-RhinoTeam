package Model;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LandingPreviewTest {
    @Test void previewsMatchRealMovesWithoutAdvancingTheTurn() {
        for (Difficulty level : Difficulty.values()) {
            var state = GameFactory.create(List.of(new PlayerSpec("A", PlayerColor.GREEN),
                new PlayerSpec("B", PlayerColor.RED)), level, new Random(8));
            var turns = new TurnManager(state, () -> 6, new MovementService(), new GameClock());
            turns.roll();
            var before = turns.snapshot();
            var p = before.players().get(0).pieces().get(0);
            assertEquals(-1, p.progress());
            assertEquals(0, p.landing());
            assertNull(before.players().get(1).pieces().get(0).landing());
            assertTrue(turns.selectPiece(0, 0).accepted());
            var moved = turns.snapshot().players().get(0).pieces().get(0);
            assertEquals(p.landing(), moved.progress());
            assertNull(moved.landing());
        }
    }

    @Test void exactFinishIsShownButOvershootAndCastleAreNot() {
        var state = GameFactory.create(List.of(new PlayerSpec("A", PlayerColor.GREEN),
            new PlayerSpec("B", PlayerColor.RED)), Difficulty.EASY, new Random(8));
        int finish = state.board().finishProgress(PlayerColor.GREEN);
        var pieces = state.currentPlayer().pieces();
        pieces.get(0).setProgress(finish-2);
        pieces.get(1).setProgress(finish-1);
        var turns = new TurnManager(state, () -> 2, new MovementService(), new GameClock());
        turns.roll();
        var views = turns.snapshot().players().get(0).pieces();
        assertEquals(finish, views.get(0).landing());
        assertNull(views.get(1).landing());
        assertNull(views.get(2).landing());
    }
}
