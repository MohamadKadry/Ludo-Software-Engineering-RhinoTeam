package Model;

import View.BoardPanel;
import org.junit.jupiter.api.Test;
import javax.swing.*;
import static org.junit.jupiter.api.Assertions.*;
import static Model.TurnManagerTest.*;

/** Pieces walk to their new square instead of jumping, and the walk ends by itself. */
class BoardAnimationTest {

    static <T> T edt(java.util.concurrent.Callable<T> task) throws Exception {
        java.util.concurrent.FutureTask<T> f = new java.util.concurrent.FutureTask<>(task);
        SwingUtilities.invokeLater(f);
        return f.get();
    }

    @Test void aMoveWalksAndThenStops() throws Exception {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        piece(s, 0, 0).setProgress(3);
        TurnManager t = turns(s, 5);
        BoardPanel board = new BoardPanel((p, k) -> { });
        JFrame frame = edt(() -> { JFrame f = new JFrame(); f.add(board); f.setSize(700, 700); f.setVisible(true); board.display(t.snapshot()); return f; });
        try {
            t.roll(); t.selectPiece(0, 0);
            assertTrue(edt(() -> { board.display(t.snapshot()); return board.animating(); }), "the piece is walking");
            Thread.sleep(2300);
            assertFalse(edt(board::animating), "the walk has finished");
            edt(() -> { board.setAnimated(false); return null; });
            TurnManager next = turns(s, 2);
            next.roll();
            assertFalse(edt(() -> { board.display(next.snapshot()); return board.animating(); }), "no walk when turned off");
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    @Test void waitingActionsRunWhenThePieceArrives() throws Exception {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        piece(s, 0, 0).setProgress(3);
        TurnManager t = turns(s, 5);
        BoardPanel board = new BoardPanel((p, k) -> { });
        java.util.concurrent.atomic.AtomicLong ranAt = new java.util.concurrent.atomic.AtomicLong();
        JFrame frame = edt(() -> { JFrame f = new JFrame(); f.add(board); f.setSize(700, 700); f.setVisible(true); board.display(t.snapshot()); return f; });
        try {
            t.roll(); t.selectPiece(0, 0);
            long start = System.currentTimeMillis();
            edt(() -> { board.display(t.snapshot()); board.whenSettled(() -> ranAt.set(System.currentTimeMillis())); return null; });
            assertEquals(0, ranAt.get(), "not before the piece arrives");
            Thread.sleep(2300);
            assertTrue(ranAt.get() - start >= 5 * 100, "ran after the 5-step walk");
            java.util.concurrent.atomic.AtomicBoolean now = new java.util.concurrent.atomic.AtomicBoolean();
            edt(() -> { board.whenSettled(() -> now.set(true)); return null; });
            assertTrue(now.get(), "nothing walking: runs at once");
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    @Test void nothingWalksWhenTheBoardIsNotOnScreen() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 6);
        BoardPanel board = new BoardPanel((p, k) -> { });
        board.display(t.snapshot());
        t.roll(); t.selectPiece(0, 0);
        board.display(t.snapshot());
        assertFalse(board.animating());
    }
}
