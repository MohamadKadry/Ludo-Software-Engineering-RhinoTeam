package View;

import Model.*;
import org.junit.jupiter.api.Test;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class ShieldLandingPanelTest {
    @Test void bothPlayersAreDrawnSeparatelyOnTheSameSquare() throws Exception {
        Board board = GameFactory.create(List.of(new PlayerSpec("A", PlayerColor.GREEN),
                new PlayerSpec("B", PlayerColor.YELLOW)), Difficulty.EASY, new Random(9)).board();
        int a = -1, b = -1;
        for (int i = 1; i < board.sharedLength(PlayerColor.GREEN); i++) {
            Square s = board.sharedPath(PlayerColor.GREEN).get(i);
            if (s.type() != SquareType.REGULAR) continue;
            int j = board.sharedPath(PlayerColor.YELLOW).indexOf(s);
            if (j > 0) { a = i; b = j; break; }
        }
        assertTrue(a > 0 && b > 0);
        Cell target = board.pieceSquare(PlayerColor.GREEN, a).cell();
        GameSnapshot landing = new GameSnapshot(board, List.of(player(0, PlayerColor.GREEN, a),
                player(1, PlayerColor.YELLOW, b)), 0, TurnPhase.AWAITING_SHIELD,
                1, 0, 0, List.of(), 0, "Waiting for shield", List.of());
        SwingUtilities.invokeAndWait(() -> {
            BoardPanel panel = new BoardPanel((p, k) -> fail("no input during shield decision"));
            panel.setSize(720, 720);
            panel.display(landing);
            var image = new BufferedImage(720, 720, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            panel.paint(g);
            g.dispose();
            Rectangle attacker = panel.pieceBounds(0).get(3);
            Rectangle defender = panel.pieceBounds(1).get(3);
            assertEquals(4, panel.pieceBounds(0).size());
            assertEquals(4, panel.pieceBounds(1).size());
            float size = 708, rim = Math.max(6, size * .022f), fs = size - 2 * rim;
            float pad = Math.max(4, fs * .012f), u = (fs - 2 * pad) / board.gridSize();
            float origin = 6 + rim + pad;
            Rectangle tile = new Rectangle((int)(origin + target.column() * u),
                    (int)(origin + target.row() * u), (int)u, (int)u);
            assertTrue(tile.contains(attacker.getCenterX(), attacker.getCenterY()));
            assertTrue(tile.contains(defender.getCenterX(), defender.getCenterY()));
            assertNotEquals(attacker.getCenterX(), defender.getCenterX());
        });
    }

    private static GameSnapshot.PlayerView player(int id, PlayerColor color, int progress) {
        return new GameSnapshot.PlayerView(id, "P" + id, color, List.of(
                new GameSnapshot.PieceView(0, progress),
                new GameSnapshot.PieceView(1, -1),
                new GameSnapshot.PieceView(2, -1),
                new GameSnapshot.PieceView(3, -1)));
    }
}
