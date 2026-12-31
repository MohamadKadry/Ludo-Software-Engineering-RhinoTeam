package View;

import Model.*;
import java.awt.image.BufferedImage;
import java.awt.event.MouseEvent;
import java.util.*;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoardAssistanceTest {
    private static int[] render(BoardPanel panel) {
        BufferedImage image = new BufferedImage(700,700,BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try { panel.paint(g); } finally { g.dispose(); }
        return image.getRGB(0,0,700,700,null,0,700);
    }

    @Test void shapesAndHoverAreReversibleAndNeverMoveAPiece() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Difficulty level : Difficulty.values()) {
                var game = GameFactory.create(List.of(new PlayerSpec("A", PlayerColor.GREEN),
                    new PlayerSpec("B", PlayerColor.RED)), level, new Random(4));
                var turns = new TurnManager(game, () -> 6, new MovementService(), new GameClock());
                turns.roll();
                var panel = new BoardPanel((p,i) -> fail("Hover must never select a piece"));
                panel.setSize(700,700);
                panel.display(turns.snapshot());
                int[] plain = render(panel);
                panel.setSymbols(true);
                assertFalse(Arrays.equals(plain, render(panel)));
                panel.setSymbols(false);
                assertArrayEquals(plain, render(panel));
                var piece = panel.pieceBounds(0).get(0);
                panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_MOVED, 0, 0,
                    (int)piece.getCenterX(), (int)piece.getCenterY(), 0, false));
                assertFalse(Arrays.equals(plain, render(panel)));
                panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_EXITED, 0, 0, -1,-1,0,false));
                assertArrayEquals(plain, render(panel));
                assertEquals(TurnPhase.AWAITING_SELECTION, turns.snapshot().phase());
            }
        });
    }
}
