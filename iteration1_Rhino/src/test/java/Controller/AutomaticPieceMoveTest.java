package Controller;

import Model.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AutomaticPieceMoveTest {
    private static final List<PlayerSpec> PLAYERS = List.of(
            new PlayerSpec("Maya", PlayerColor.GREEN), new PlayerSpec("Omar", PlayerColor.BLUE));

    private static TurnManager start(int... rolls) {
        GameState state = GameFactory.create(PLAYERS, Difficulty.EASY, new Random(42));
        return new TurnManager(state, sequence(rolls), new MovementService(), new GameClock());
    }

    private static Die sequence(int... rolls) {
        int[] index = {0};
        return () -> rolls[index[0]++];
    }

    private static int progress(TurnManager turns, int piece) {
        return turns.snapshot().players().get(0).pieces().get(piece).progress();
    }

    @Test void aSingleReleasedPieceMovesAutomaticallyOnTheExtraRoll() {
        TurnManager turns = start(6, 3);
        GameController.rollHumanTurn(turns);
        assertEquals(TurnPhase.AWAITING_SELECTION, turns.snapshot().phase());
        turns.selectPiece(0, 0);
        assertEquals(0, progress(turns, 0));
        GameController.rollHumanTurn(turns);
        assertEquals(3, progress(turns, 0));
        assertEquals(1, turns.snapshot().currentPlayer());
        assertEquals(TurnPhase.READY_TO_ROLL, turns.snapshot().phase());
    }

    @Test void anotherSixStillLetsThePlayerChooseToReleaseOrMove() {
        TurnManager turns = start(6, 6, 6);
        GameController.rollHumanTurn(turns);
        turns.selectPiece(0, 0);
        GameController.rollHumanTurn(turns);
        assertEquals(TurnPhase.AWAITING_SELECTION, turns.snapshot().phase());
        assertEquals(List.of(0, 1, 2, 3), turns.snapshot().availablePieces());
        assertEquals(0, progress(turns, 0));
        turns.selectPiece(0, 0);
        GameController.rollHumanTurn(turns);
        assertEquals(6, progress(turns, 0));
        assertEquals(1, turns.snapshot().currentPlayer(), "third six is still cancelled");
    }

    @Test void twoPiecesOnTheBoardStillRequireSelection() {
        TurnManager turns = start(6, 6, 3);
        GameController.rollHumanTurn(turns);
        turns.selectPiece(0, 0);
        GameController.rollHumanTurn(turns);
        turns.selectPiece(0, 1);
        GameController.rollHumanTurn(turns);
        assertEquals(TurnPhase.AWAITING_SELECTION, turns.snapshot().phase());
        assertEquals(List.of(0, 1), turns.snapshot().availablePieces());
        assertEquals(0, progress(turns, 0));
        assertEquals(0, progress(turns, 1));
    }

    @Test void allPiecesInCastlePassNormally() {
        TurnManager turns = start(4);
        GameController.rollHumanTurn(turns);
        assertEquals(-1, progress(turns, 0));
        assertEquals(TurnPhase.READY_TO_ROLL, turns.snapshot().phase());
        assertEquals(1, turns.snapshot().currentPlayer());
    }

    private static TurnManager withPositions(GameSettings settings, DiceStrategy dice, List<Integer> green) {
        SavedGame saved = new SavedGame(settings, 42L, "2026-01-01T12:00:00", 0,
                List.of(new SavedGame.SavedPlayer("Maya", PlayerColor.GREEN, green),
                        new SavedGame.SavedPlayer("Omar", PlayerColor.BLUE, List.of(-1, -1, -1, -1))),
                List.of(), new SavedGame.Turn(0, 0, false, false, Set.of(), Set.of()));
        return new TurnManager(saved.rebuild(), dice, new MovementService(), new GameClock());
    }

    @Test void cannotAutoMovePastTheFinish() {
        GameSettings easy = GameSettings.of(Difficulty.EASY);
        int finish = GameFactory.create(PLAYERS, easy, new Random(42)).board().finishProgress(PlayerColor.GREEN);
        TurnManager turns = withPositions(easy, new StandardDiceStrategy(() -> 4),
                List.of(finish - 1, -1, -1, -1));
        GameController.rollHumanTurn(turns);
        assertEquals(finish - 1, progress(turns, 0));
        assertEquals(1, turns.snapshot().currentPlayer());
    }

    @Test void finishedPiecesDoNotCountAsActivePieces() {
        GameSettings easy = GameSettings.of(Difficulty.EASY);
        int finish = GameFactory.create(PLAYERS, easy, new Random(42)).board().finishProgress(PlayerColor.GREEN);
        TurnManager turns = withPositions(easy, new StandardDiceStrategy(() -> 3), List.of(0, finish, -1, -1));
        GameController.rollHumanTurn(turns);
        assertEquals(3, progress(turns, 0));
        assertEquals(finish, progress(turns, 1));
    }

    @Test void mediumUsesTheExistingBoostedSteps() {
        var rules = GameSettings.custom(Difficulty.MEDIUM, 0, 0, 0, 0, 0, DiceKind.BOOST);
        TurnManager turns = withPositions(rules, new BoostDiceStrategy(() -> 3, () -> 3), List.of(0, -1, -1, -1));
        GameController.rollHumanTurn(turns);
        assertEquals(6, progress(turns, 0));
    }

    @Test void hardUsesTheExistingUltraBoostedSteps() {
        var rules = GameSettings.custom(Difficulty.HARD, 0, 0, 0, 0, 0, DiceKind.ULTRABOOST);
        TurnManager turns = withPositions(rules, new UltraBoostDiceStrategy(() -> 3, () -> 4), List.of(0, -1, -1, -1));
        GameController.rollHumanTurn(turns);
        assertEquals(9, progress(turns, 0));
    }

    @Test void zeroBoostStillPreventsMovement() {
        var rules = GameSettings.custom(Difficulty.MEDIUM, 0, 0, 0, 0, 0, DiceKind.BOOST);
        TurnManager turns = withPositions(rules, new BoostDiceStrategy(() -> 3, () -> 1), List.of(0, -1, -1, -1));
        GameController.rollHumanTurn(turns);
        assertEquals(0, progress(turns, 0));
        assertEquals(1, turns.snapshot().currentPlayer());
    }

    @Test
    @org.junit.jupiter.api.Tag("gui")
    void clickingRollMovesTheOnlyPieceWithoutAnotherClick() throws Exception {
        ControllerUiTest.edt(() -> {
            GameController controller = new GameController(() -> sequence(6, 3));
            try {
                controller.window().setAnimated(false);
                controller.show();
                controller.startGame(PLAYERS, Difficulty.EASY);
                javax.swing.JButton roll = (javax.swing.JButton)
                        ControllerUiTest.find(controller.window(), "roll");
                roll.doClick();
                ((javax.swing.JButton) ControllerUiTest.find(controller.window(), "piece0")).doClick();
                assertTrue(roll.isEnabled());
                roll.doClick();
                GameSnapshot after = controller.snapshot();
                assertEquals(3, after.players().get(0).pieces().get(0).progress());
                assertEquals(1, after.currentPlayer());
                assertTrue(roll.isEnabled());
            } finally {
                controller.window().dispose();
            }
            return null;
        });
    }
}
