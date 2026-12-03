package View;

import Model.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

/** The Home (finish) area shows every finished soldier, and special squares explain themselves on hover. */
@Tag("gui")
class BoardPanelTest {
    static final int SIZE = 720;

    record Setup(BoardPanel panel, Board board, GameState state) { }

    /** A 4-player game where Green has all four pieces home and Red has three. */
    static Setup paintedBoard(Difficulty difficulty) throws Exception {
        AtomicReference<Setup> out = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            List<PlayerSpec> specs = new ArrayList<>();
            for (int i = 0; i < 4; i++) specs.add(new PlayerSpec("P" + i, PlayerColor.values()[i]));
            GameState state = GameFactory.create(specs, difficulty, new Random(5));
            Board board = state.board();
            Model.TestAccess.finish(state, 0, 4); Model.TestAccess.finish(state, 3, 3);
            TurnManager turns = new TurnManager(state, () -> 3, new MovementService(), new GameClock(() -> 0L));
            BoardPanel panel = new BoardPanel((p, k) -> { });
            panel.setSize(SIZE, SIZE); panel.display(turns.snapshot());
            BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics(); panel.paint(g); g.dispose();
            out.set(new Setup(panel, board, state));
        });
        return out.get();
    }

    static Point centreOf(Setup s, Cell cell) {
        float size = SIZE - 12, rim = Math.max(6, size * 0.022f), fs = size - 2 * rim, pad = Math.max(4, fs * 0.012f);
        float u = (fs - 2 * pad) / s.board().gridSize(), origin = 6 + rim + pad;
        return new Point(Math.round(origin + (cell.column() + 0.5f) * u), Math.round(origin + (cell.row() + 0.5f) * u));
    }

    static String tooltipAt(Setup s, Point p) throws Exception {
        AtomicReference<String> text = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> text.set(s.panel().getToolTipText(
            new MouseEvent(s.panel(), MouseEvent.MOUSE_MOVED, 0, 0, p.x, p.y, 0, false))));
        return text.get();
    }

    @ParameterizedTest @EnumSource(Difficulty.class)
    void everyFinishedSoldierHasItsOwnSpotInTheHomeArea(Difficulty difficulty) throws Exception {
        Setup s = paintedBoard(difficulty);
        List<Rectangle> spots = s.panel().pieceBounds(0);
        long homeGreen = s.state().players().get(0).pieces().stream().filter(p -> p.progress() == s.board().finishProgress(PlayerColor.GREEN)).count();
        assertEquals(4, homeGreen);
        List<Point> centres = spots.stream().map(r -> new Point((int) r.getCenterX(), (int) r.getCenterY())).distinct().toList();
        assertEquals(4, centres.size(), "four finished soldiers, four different places");
        int middle = s.board().gridSize() / 2;
        Point a = centreOf(s, new Cell(middle - 1, middle - 1)), b = centreOf(s, new Cell(middle + 1, middle + 1));
        int half = (b.x - a.x) / 4;   // half a cell
        for (Point c : centres)
            assertTrue(c.x > a.x - half && c.x < b.x + half && c.y > a.y - half && c.y < b.y + half, "inside the Home medallion: " + c);
    }

    @ParameterizedTest @EnumSource(Difficulty.class)
    void specialSquaresExplainThemselvesOnHover(Difficulty difficulty) throws Exception {
        Setup s = paintedBoard(difficulty);
        for (Square square : s.board().route()) {
            String text = tooltipAt(s, centreOf(s, square.cell()));
            switch (square.type()) {
                case PROTECTED -> assertTrue(text.startsWith("Safe square"), text);
                case START -> assertTrue(text.contains("start square"), text);
                case SURPRISE -> assertTrue(text.startsWith("Surprise square"), text);
                case QUESTION -> assertTrue(text.contains("question") && text.contains(switch (square.questionDifficulty()) {
                    case EASY -> "1 step"; case MEDIUM -> "2 steps"; case HARD -> "3 steps"; }), text);
                case ARROW -> assertTrue(text.contains("home path"), text);
                default -> { }
            }
        }
        // Blue has no finished pieces, so its wedge of the Home medallion shows the Home tooltip.
        int middle = s.board().gridSize() / 2;
        Point f = centreOf(s, s.board().atProgress(PlayerColor.BLUE, s.board().finishProgress(PlayerColor.BLUE)).cell());
        Point m = centreOf(s, new Cell(middle, middle));
        Point inWedge = new Point(m.x + (f.x - m.x) * 13 / 10, m.y + (f.y - m.y) * 13 / 10);
        String home = tooltipAt(s, inWedge);
        assertTrue(home.startsWith("Home for P2: 0 of 4"), home);
        String greenHome = tooltipAt(s, centreOf(s, new Cell(middle - 1, middle - 1)));
        assertNotNull(greenHome);
    }
}
