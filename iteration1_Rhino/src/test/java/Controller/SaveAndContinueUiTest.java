package Controller;

import Model.*;
import org.junit.jupiter.api.*;

import javax.swing.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: close the game in the middle and continue it later from the main menu. */
@Tag("gui")
class SaveAndContinueUiTest {
    private final SavedGameStore disk = SavedGameStore.inMemory();   // shared, like the file on disk
    private GameController first, second;

    @AfterEach void close() throws Exception {
        ControllerUiTest.edt(() -> { for (GameController c : new GameController[]{first, second}) if (c != null) c.window().dispose(); return null; });
    }

    private GameController open() { return open(() -> () -> 6); }

    private GameController open(java.util.function.Supplier<Die> dice) {
        GameController c = new GameController(dice);
        c.useSaves(disk);
        c.window().setAnimated(false);
        c.show();
        return c;
    }

    @Test void aContinuedGameIsExactlyWhereItWasLeft() throws Exception {
        ControllerUiTest.edt(() -> {
            first = open();
            first.startGame(List.of(new PlayerSpec("Worod", PlayerColor.YELLOW), new PlayerSpec("Ayat", PlayerColor.BLUE)), Difficulty.EASY);
            first.roll(); first.selectPiece(0, 0);   // 6: piece 1 leaves the castle, another roll
            first.roll(); first.selectPiece(0, 0);   // 6 again: piece 1 moves 6
            GameSnapshot before = first.snapshot();
            assertTrue(disk.exists(), "the game is saved after every step");
            first.window().dispose();                // the player closes the game

            second = open();
            JButton cont = (JButton) ControllerUiTest.find(second.window(), "continueGame");
            assertTrue(cont.isVisible(), "the main menu offers to continue");
            assertTrue(cont.getToolTipText().contains("Worod"));
            cont.doClick();
            GameSnapshot after = second.snapshot();
            assertEquals(before.currentPlayer(), after.currentPlayer());
            assertEquals(before.players(), after.players(), "names, colours and every piece position");
            assertEquals(before.consecutiveSixes(), after.consecutiveSixes(), "the two sixes are remembered: a third would be cancelled");
            assertEquals(before.board().route().stream().map(Square::type).toList(), after.board().route().stream().map(Square::type).toList());
            assertEquals(TurnPhase.READY_TO_ROLL, after.phase());
            assertTrue(ControllerUiTest.find(second.window(), "board").isShowing());
            return null;
        });
    }

    @Test void withoutASavedGameThereIsNoContinueButton() throws Exception {
        ControllerUiTest.edt(() -> {
            first = open();
            assertFalse(ControllerUiTest.find(first.window(), "continueGame").isVisible());
            return null;
        });
    }

    @Test void aFinishedGameIsNotKept() throws Exception {
        ControllerUiTest.edt(() -> {
            int[] seq = {6, 4, 6, 5, 3, 6, 2, 1, 6, 6, 5};   // varied rolls, so the match can end
            int[] at = {0};
            first = open(() -> () -> seq[at[0]++ % seq.length]);
            first.startGame(List.of(new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE)), Difficulty.EASY);
            assertTrue(disk.exists(), "saved while it is played");
            for (int step = 0; step < 200_000 && !first.snapshot().finished(); step++) {
                GameSnapshot s = first.snapshot();
                if (s.phase() == TurnPhase.AWAITING_SELECTION) first.selectPiece(s.currentPlayer(), s.availablePieces().get(0));
                else first.roll();
            }
            assertTrue(first.snapshot().finished());
            assertFalse(disk.exists(), "nothing to continue after the end of the match");
            return null;
        });
    }
}
