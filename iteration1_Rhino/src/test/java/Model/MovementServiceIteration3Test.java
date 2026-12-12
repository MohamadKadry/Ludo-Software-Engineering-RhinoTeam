package Model;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MovementServiceIteration3Test {
    private GameState state;
    private MovementService movement;

    @BeforeEach
    void setUp() {
        state = newGame(Difficulty.EASY);
        movement = new MovementService();
    }

    @Test
    @DisplayName("MS-U01 Reject a standard die above six")
    void rejectsOutOfRangeStandardDie() {
        var failure = assertThrows(IllegalArgumentException.class,
            () -> movement.availablePieces(state, 0, 7));

        assertEquals("The standard die must be 1-6.", failure.getMessage());
        assertTrue(state.players().stream()
            .flatMap(player -> player.pieces().stream()).allMatch(Piece::inCastle));
    }

    @Test
    @DisplayName("MS-U02 Release from the castle on six with a zero multiplier")
    void releasesCastlePieceWithZeroMultiplier() {
        state = newGame(Difficulty.MEDIUM);
        var roll = new DiceRoll(DiceKind.BOOST, 6, 1);

        assertTrue(movement.move(state, 0, 0, roll).accepted());
        assertEquals(0, green(0).progress());
        assertEquals(SquareType.START, state.board().pieceSquare(PlayerColor.GREEN, 0).type());
    }

    @Test
    @DisplayName("MS-U03 Do not use a boosted six for castle release")
    void doesNotReleaseOnBoostedSixFromStepThree() {
        state = newGame(Difficulty.MEDIUM);
        var roll = new DiceRoll(DiceKind.BOOST, 3, 3);

        assertTrue(movement.availablePieces(state, 0, roll).isEmpty());
        assertFalse(movement.move(state, 0, 0, roll).accepted());
        assertEquals(-1, green(0).progress());
    }

    @Test
    @DisplayName("MS-U04 Keep both pieces on a protected start")
    void protectedStartPreventsCapture() {
        green(0).setProgress(12);
        yellow(0).setProgress(0);

        assertTrue(movement.move(state, 0, 0, 1).accepted());
        assertEquals(13, green(0).progress());
        assertEquals(0, yellow(0).progress());
    }

    @Test
    @DisplayName("MS-U05 Capture on a regular square and require six to release")
    void capturesOnRegularSquareAndRequiresSixForRelease() {
        green(0).setProgress(13);
        yellow(0).setProgress(1);
        var landing = state.board().pieceSquare(PlayerColor.GREEN, 14);
        assertEquals(SquareType.REGULAR, landing.type());
        assertEquals(landing.cell(), state.board().pieceSquare(PlayerColor.YELLOW, 1).cell());

        assertTrue(movement.move(state, 0, 0, 1).accepted());
        assertEquals(14, green(0).progress());
        assertEquals(-1, yellow(0).progress());
        assertTrue(movement.availablePieces(state, 1, 5).isEmpty());
        assertTrue(movement.availablePieces(state, 1, 6).contains(0));
    }

    @Test
    @DisplayName("MS-U06 Keep a shared-route piece still on a zero multiplier")
    void doesNotMoveSharedRoutePieceWithZeroMultiplier() {
        state = newGame(Difficulty.MEDIUM);
        green(0).setProgress(5);
        var roll = new DiceRoll(DiceKind.BOOST, 4, 1);

        assertTrue(movement.availablePieces(state, 0, roll).isEmpty());
        assertFalse(movement.move(state, 0, 0, roll).accepted());
        assertEquals(5, green(0).progress());
    }

    @Test
    @DisplayName("MS-U07 Allow a partial move when no full move is available")
    void partialMoveStopsBeforeDoubleBlock() {
        green(0).setProgress(10);
        placeYellowBlock();

        assertEquals(List.of(0), movement.availablePieces(state, 0, 4));
        assertTrue(movement.move(state, 0, 0, 4).accepted());
        assertEquals(12, green(0).progress());
    }

    @Test
    @DisplayName("MS-U08 Prefer an available full move to a partial one")
    void fullMoveTakesPriorityOverPartialMove() {
        green(0).setProgress(10);
        green(1).setProgress(20);
        placeYellowBlock();

        assertEquals(List.of(1), movement.availablePieces(state, 0, 4));
        assertFalse(movement.move(state, 0, 0, 4).accepted());
        assertEquals(10, green(0).progress());
        assertTrue(movement.move(state, 0, 1, 4).accepted());
        assertEquals(24, green(1).progress());
    }

    @Test
    @DisplayName("MS-U09 Use the step die for a piece already on its home path")
    void ignoresBoostWhenAlreadyOnHomePath() {
        state = newGame(Difficulty.MEDIUM);
        int home = state.board().sharedLength(PlayerColor.GREEN);
        green(0).setProgress(home);
        var roll = new DiceRoll(DiceKind.BOOST, 3, 3);

        assertTrue(movement.move(state, 0, 0, roll).accepted());
        assertEquals(home + 3, green(0).progress());
        assertEquals(SquareType.HOME,
            state.board().pieceSquare(PlayerColor.GREEN, green(0).progress()).type());
    }

    @Test
    @DisplayName("MS-U10 Reject a roll above the remaining distance")
    void rejectsFinishOvershoot() {
        int finish = state.board().finishProgress(PlayerColor.GREEN);
        green(0).setProgress(finish - 2);

        assertTrue(movement.availablePieces(state, 0, 3).isEmpty());
        assertFalse(movement.move(state, 0, 0, 3).accepted());
        assertEquals(finish - 2, green(0).progress());
    }

    @Test
    @DisplayName("MS-U11 Reach the finish with the exact remaining distance")
    void finishesOnExactStep() {
        int finish = state.board().finishProgress(PlayerColor.GREEN);
        green(0).setProgress(finish - 2);

        assertTrue(movement.move(state, 0, 0, 2).accepted());
        assertEquals(finish, green(0).progress());
        assertTrue(movement.availablePieces(state, 0, 1).isEmpty());
    }

    @Test
    @DisplayName("MS-U12 Do not return a question level on the home path")
    void noQuestionLevelWhenAlreadyOnHomePath() {
        state = newGame(Difficulty.MEDIUM);
        int home = state.board().sharedLength(PlayerColor.GREEN);
        green(0).setProgress(home);

        assertNull(movement.questionLevel(state, 0, 0));
        assertEquals(home, green(0).progress());
    }

    @Test
    @DisplayName("MS-U13 Stop a backward move at a Double Block")
    void backwardEffectStopsBeforeDoubleBlock() {
        green(0).setProgress(15);
        placeYellowBlock();

        assertEquals(1, movement.moveBack(state, 0, 0, 4));
        assertEquals(14, green(0).progress());
    }

    @Test
    @DisplayName("MS-U14 Enter the home path with a standard roll")
    void standardRollCarriesRemainingStepsIntoHomePath() {
        int home = state.board().sharedLength(PlayerColor.GREEN);
        green(0).setProgress(home - 2);

        assertTrue(movement.move(state, 0, 0, 3).accepted());
        assertEquals(home + 1, green(0).progress());
        assertEquals(state.board().homePath(PlayerColor.GREEN).get(1),
            state.board().pieceSquare(PlayerColor.GREEN, green(0).progress()));
    }

    private static GameState newGame(Difficulty difficulty) {
        return GameFactory.create(List.of(
            new PlayerSpec("Green", PlayerColor.GREEN),
            new PlayerSpec("Yellow", PlayerColor.YELLOW)), difficulty, new Random(19));
    }

    private Piece green(int pieceId) {
        return state.players().get(0).pieces().get(pieceId);
    }

    private Piece yellow(int pieceId) {
        return state.players().get(1).pieces().get(pieceId);
    }

    private void placeYellowBlock() {
        yellow(0).setProgress(0);
        yellow(1).setProgress(0);
    }
}
