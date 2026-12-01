package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pins board details to the Ludo V2 pictures and rules (page 2, 3, 4). */
class RulesV2Test {
    static Board board(Difficulty d, long seed) { return BoardFactory.forDifficulty(d).createBoard(new Random(seed)); }

    @Test void easyStartAndArrowSquaresMatchThePicture() {
        Board b = board(Difficulty.EASY, 1);
        Map<PlayerColor, Cell[]> picture = Map.of(
            PlayerColor.GREEN, new Cell[]{new Cell(1, 6), new Cell(0, 7)},
            PlayerColor.YELLOW, new Cell[]{new Cell(8, 1), new Cell(7, 0)},
            PlayerColor.BLUE, new Cell[]{new Cell(13, 8), new Cell(14, 7)},
            PlayerColor.RED, new Cell[]{new Cell(6, 13), new Cell(7, 14)});
        for (PlayerColor c : PlayerColor.values()) {
            assertEquals(picture.get(c)[0], b.atProgress(c, 0).cell(), c + " start");
            assertEquals(SquareType.START, b.atProgress(c, 0).type());
            assertEquals(picture.get(c)[1], b.atProgress(c, b.sharedLength(c) - 1).cell(), c + " arrow");
            assertEquals(51, b.sharedLength(c), "a lap runs from the start square to the colour's own arrow");
        }
    }

    @Test void hardArrowsFormAStaircaseAsInThePicture() {
        Board b = board(Difficulty.HARD, 1);
        Set<Cell> redArrows = new HashSet<>();
        for (Square s : b.route()) if (s.type() == SquareType.ARROW && s.color() == PlayerColor.RED) redArrows.add(s.cell());
        assertEquals(Set.of(new Cell(0, 7), new Cell(1, 8), new Cell(2, 9)), redArrows);
    }

    @Test void mediumArrowsMatchThePicture() {
        Board b = board(Difficulty.MEDIUM, 1);
        Set<Cell> redArrows = new HashSet<>();
        for (Square s : b.route()) if (s.type() == SquareType.ARROW && s.color() == PlayerColor.RED) redArrows.add(s.cell());
        assertEquals(Set.of(new Cell(0, 7), new Cell(1, 8)), redArrows);
    }

    /** Every step of every path goes to a neighbouring square, except the usual diagonal step around each inner corner. */
    @ParameterizedTest @EnumSource(Difficulty.class)
    void pathsHaveNoJumpsBetweenRings(Difficulty d) {
        for (long seed = 0; seed < 5; seed++) {
            Board b = board(d, seed);
            for (PlayerColor c : PlayerColor.values()) {
                int diagonal = 0;
                for (int i = 1; i <= b.finishProgress(c); i++) {
                    Cell x = b.atProgress(c, i - 1).cell(), y = b.atProgress(c, i).cell();
                    int dx = Math.abs(x.column() - y.column()), dy = Math.abs(x.row() - y.row());
                    assertEquals(1, Math.max(dx, dy), d + " " + c + " " + x + " -> " + y);
                    if (dx + dy == 2) {
                        diagonal++;
                        int middle = b.gridSize() / 2;   // corner steps only happen next to the centre cross
                        assertTrue(Math.abs(x.column() - middle) <= 2 && Math.abs(x.row() - middle) <= 2, d + " " + c + " jump at " + x + " -> " + y);
                    }
                }
                assertEquals(4, diagonal, d + " " + c + ": only the four inner corners");
            }
        }
    }

    @Test void questionEffectsFollowThePage4Table() {
        assertEquals(1, QuestionEffect.steps(Difficulty.EASY, true));   assertEquals(-1, QuestionEffect.steps(Difficulty.EASY, false));
        assertEquals(2, QuestionEffect.steps(Difficulty.MEDIUM, true)); assertEquals(-2, QuestionEffect.steps(Difficulty.MEDIUM, false));
        assertEquals(3, QuestionEffect.steps(Difficulty.HARD, true));   assertEquals(-3, QuestionEffect.steps(Difficulty.HARD, false));
    }
}
