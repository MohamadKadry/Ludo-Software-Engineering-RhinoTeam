package Controller;

import Model.*;
import View.GameObserver;
import View.GameStatePublisher;
import org.junit.jupiter.api.*;
import java.util.ArrayList;
import java.util.List;
import static Controller.ControllerUiTest.edt;
import static org.junit.jupiter.api.Assertions.*;

/** Observer pattern: the controller publishes each new game state once, to every listener. */
@Tag("gui")
class ObserverTest {
    @Test void everyMoveIsPublishedToEveryObserverOnce() throws Exception {
        List<GameSnapshot> seenA = new ArrayList<>(), seenB = new ArrayList<>();
        GameController[] c = new GameController[1];
        edt(() -> {
            c[0] = new GameController(() -> () -> 6);
            c[0].show();
            c[0].addObserver(seenA::add);
            c[0].addObserver(seenB::add);
            c[0].startGame(List.of(new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE)), Difficulty.EASY);
            c[0].roll();
            c[0].selectPiece(0, 0);
            return null;
        });
        assertEquals(2, seenA.size(), "one roll + one move");
        assertEquals(seenA, seenB);
        assertEquals(TurnPhase.AWAITING_SELECTION, seenA.get(0).phase());
        assertEquals(0, seenA.get(1).players().get(0).pieces().get(0).progress());
        edt(() -> { c[0].window().dispose(); return null; });
    }

    @Test void thePublisherIgnoresDuplicatesAndCanRemove() {
        GameStatePublisher p = new GameStatePublisher();
        int[] calls = {0};
        GameObserver o = s -> calls[0]++;
        p.addObserver(o); p.addObserver(o);
        p.notifyObservers(null);
        assertEquals(1, calls[0]);
        p.removeObserver(o);
        p.notifyObservers(null);
        assertEquals(1, calls[0]);
        assertThrows(NullPointerException.class, () -> p.addObserver(null));
    }
}
