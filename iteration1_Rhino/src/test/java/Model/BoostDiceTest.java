package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** T44/T45: Boost and UltraBoost dice (Ludo V2, "Game dice") and how a turn uses them. */
class BoostDiceTest {
    /** A strategy that returns fixed rolls, given as step,face pairs. */
    static DiceStrategy fixed(DiceKind kind, int... stepFacePairs) {
        Iterator<DiceRoll> rolls = new ArrayList<DiceRoll>() {{
            for (int i = 0; i < stepFacePairs.length; i += 2) add(new DiceRoll(kind, stepFacePairs[i], stepFacePairs[i + 1]));
        }}.iterator();
        return new DiceStrategy() {
            @Override public DiceKind kind() { return kind; }
            @Override public DiceRoll roll() { return rolls.next(); }
        };
    }
    static GameState state() { return ModelTest.state(2); }
    static TurnManager turns(GameState s, DiceStrategy dice) {
        return new TurnManager(s, dice, new MovementService(), new GameClock(() -> 0L));
    }
    /** All helpers refer to player 0 (who moves first), even after the turn has passed. */
    static int shared(GameState s) { return s.board().sharedLength(s.players().get(0).color()); }
    static int finish(GameState s) { return s.board().finishProgress(s.players().get(0).color()); }
    static Piece piece(GameState s, int id) { return s.players().get(0).pieces().get(id); }

    // --- The dice -----------------------------------------------------------------------------

    @ParameterizedTest(name = "Boost face {0} gives x{1}")
    @CsvSource({"1,0", "2,1", "3,2"})
    void boostMultiplierIsFaceMinusOne(int face, int multiplier) {
        for (int step = 1; step <= 6; step++) {
            DiceRoll roll = new DiceRoll(DiceKind.BOOST, step, face);
            assertEquals(multiplier, roll.multiplier());
            assertEquals(step * multiplier, roll.boosted());
        }
    }

    @ParameterizedTest(name = "UltraBoost face {0} gives x{1}")
    @CsvSource({"1,0", "2,1", "3,2", "4,3", "5,4", "6,5"})
    void ultraBoostMultiplierIsFaceMinusOne(int face, int multiplier) {
        for (int step = 1; step <= 6; step++) {
            DiceRoll roll = new DiceRoll(DiceKind.ULTRABOOST, step, face);
            assertEquals(multiplier, roll.multiplier());
            assertEquals(step * multiplier, roll.boosted());
        }
    }

    @Test void standardDiceUseTheStepDieUnchanged() {
        for (int step = 1; step <= 6; step++) {
            DiceRoll roll = DiceRoll.standard(step);
            assertEquals(1, roll.multiplier()); assertEquals(step, roll.boosted());
        }
    }

    @Test void outOfRangeDiceAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.BOOST, 3, 4));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.BOOST, 3, 0));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.ULTRABOOST, 3, 7));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.ULTRABOOST, 0, 2));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.STANDARD, 7, 0));
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.STANDARD, 3, 2));
        assertThrows(IllegalArgumentException.class, () -> new RandomDie(0));
    }

    @ParameterizedTest @EnumSource(Difficulty.class)
    void eachDifficultyGetsItsOwnDiceStrategy(Difficulty difficulty) {
        List<Integer> facesAsked = new ArrayList<>();
        DiceStrategy dice = DiceStrategy.forDifficulty(difficulty, () -> 4, faces -> { facesAsked.add(faces); return () -> faces; });
        DiceRoll roll = dice.roll();
        switch (difficulty) {
            case EASY -> { assertInstanceOf(StandardDiceStrategy.class, dice); assertEquals(List.of(), facesAsked); assertEquals(4, roll.boosted()); }
            case MEDIUM -> { assertInstanceOf(BoostDiceStrategy.class, dice); assertEquals(List.of(3), facesAsked); assertEquals(4 * 2, roll.boosted()); }
            case HARD -> { assertInstanceOf(UltraBoostDiceStrategy.class, dice); assertEquals(List.of(6), facesAsked); assertEquals(4 * 5, roll.boosted()); }
        }
        assertEquals(difficulty == Difficulty.EASY ? DiceKind.STANDARD
            : difficulty == Difficulty.MEDIUM ? DiceKind.BOOST : DiceKind.ULTRABOOST, dice.kind());
    }

    /** Each face of a fair die comes up about equally often (seeded, so the test is repeatable). */
    @ParameterizedTest @CsvSource({"3", "6"})
    void boostDiceHaveEqualChances(int faces) {
        RandomDie die = new RandomDie(faces, new Random(2026));
        int rolls = 60_000; int[] counts = new int[faces + 1];
        for (int i = 0; i < rolls; i++) {
            int value = die.roll();
            assertTrue(value >= 1 && value <= faces, "out of range: " + value);
            counts[value]++;
        }
        double expected = (double) rolls / faces;
        for (int face = 1; face <= faces; face++)
            assertEquals(expected, counts[face], expected * 0.05, "face " + face + " came up " + counts[face] + " times");
    }

    @Test void productionStrategiesRollWithinRange() {
        Random random = new Random(7);
        for (Difficulty d : Difficulty.values()) {
            DiceStrategy dice = DiceStrategy.forDifficulty(d, new RandomDie(random), f -> new RandomDie(f, random));
            Set<Integer> multipliers = new TreeSet<>();
            for (int i = 0; i < 2_000; i++) multipliers.add(dice.roll().multiplier());
            assertEquals(switch (d) { case EASY -> Set.of(1); case MEDIUM -> Set.of(0, 1, 2); case HARD -> Set.of(0, 1, 2, 3, 4, 5); },
                multipliers, d + " multipliers");
        }
    }

    // --- How a turn uses them -----------------------------------------------------------------

    @Test void stepSixReleasesAPieceEvenWhenTheBoostIsZero() {
        GameState s = state();
        TurnManager t = turns(s, fixed(DiceKind.BOOST, 6, 1));
        t.roll();
        assertEquals(List.of(0, 1, 2, 3), t.snapshot().availablePieces());
        assertTrue(t.selectPiece(0, 2).accepted());
        assertEquals(0, piece(s, 2).progress());
        assertEquals(0, s.currentPlayerIndex(), "a step 6 still grants another roll");
    }

    @Test void releaseIgnoresTheBoostAndBoardPieceUsesTheMultipliedResult() {
        GameState s = state(); piece(s, 0).setProgress(5);
        TurnManager t = turns(s, fixed(DiceKind.BOOST, 6, 3, 6, 3));
        t.roll();
        assertEquals(List.of(0, 1, 2, 3), t.snapshot().availablePieces());
        assertTrue(t.selectPiece(0, 1).accepted());
        assertEquals(0, piece(s, 1).progress(), "the released piece goes to the start square, not 12 steps");
        t.roll();
        assertTrue(t.selectPiece(0, 0).accepted());
        assertEquals(5 + 12, piece(s, 0).progress(), "6 x 2 = 12 on the shared route");
    }

    @Test void zeroMultiplierMeansSharedRoutePiecesCannotMove() {
        GameState s = state(); piece(s, 0).setProgress(10);
        TurnManager t = turns(s, fixed(DiceKind.ULTRABOOST, 4, 1));
        MoveResult result = t.roll();
        assertTrue(result.message().contains("no piece can move"), result.message());
        assertEquals(10, piece(s, 0).progress());
        assertEquals(1, s.currentPlayerIndex(), "the turn passes");
    }

    @Test void homePathPieceMovesByTheStepDieOnly() {
        GameState s = state(); piece(s, 0).setProgress(shared(s));
        TurnManager t = turns(s, fixed(DiceKind.BOOST, 2, 3));
        t.roll();
        assertEquals(List.of(0), t.snapshot().availablePieces());
        assertTrue(t.selectPiece(0, 0).accepted());
        assertEquals(shared(s) + 2, piece(s, 0).progress(), "2, not 2 x 2 = 4");
    }

    @Test void homePathPieceStillMovesWhenTheMultiplierIsZero() {
        GameState s = state(); piece(s, 0).setProgress(shared(s)); piece(s, 1).setProgress(10);
        TurnManager t = turns(s, fixed(DiceKind.ULTRABOOST, 3, 1));
        t.roll();
        assertEquals(List.of(0), t.snapshot().availablePieces());
        assertTrue(t.selectPiece(0, 0).accepted());
        assertEquals(shared(s) + 3, piece(s, 0).progress());
        assertEquals(10, piece(s, 1).progress());
    }

    @Test void playerChoosesBetweenHomePathByStepAndSharedRouteByBoost() {
        GameState s = state(); piece(s, 0).setProgress(shared(s)); piece(s, 1).setProgress(10);
        TurnManager t = turns(s, fixed(DiceKind.ULTRABOOST, 2, 4));
        t.roll();
        assertEquals(List.of(0, 1), t.snapshot().availablePieces());
        assertTrue(t.selectPiece(0, 1).accepted());
        assertEquals(10 + 6, piece(s, 1).progress(), "2 x 3 = 6 on the shared route");
        assertEquals(shared(s), piece(s, 0).progress());
    }

    @Test void multipliedMoveMayEnterTheHomePath() {
        GameState s = state(); piece(s, 0).setProgress(shared(s) - 2);
        TurnManager t = turns(s, fixed(DiceKind.BOOST, 3, 3));
        t.roll();
        assertTrue(t.selectPiece(0, 0).accepted());
        assertEquals(shared(s) - 2 + 6, piece(s, 0).progress(), "3 x 2 = 6 carries it 4 squares into the home path");
    }

    @Test void multipliedMoveCannotOvershootTheFinish() {
        GameState s = state(); piece(s, 0).setProgress(finish(s) - 7);
        TurnManager t = turns(s, fixed(DiceKind.BOOST, 4, 3));
        MoveResult result = t.roll();
        assertTrue(result.message().contains("no piece can move"), result.message());
        assertEquals(finish(s) - 7, piece(s, 0).progress());
    }

    @Test void ultraBoostCanMoveThirtySteps() {
        GameState s = state(); piece(s, 0).setProgress(3);
        TurnManager t = turns(s, fixed(DiceKind.ULTRABOOST, 6, 6));
        t.roll();
        assertTrue(t.selectPiece(0, 0).accepted());
        assertEquals(3 + 30, piece(s, 0).progress());
    }

    @Test void multipliedMoveStopsBeforeAnOpposingBlock() {
        GameState s = state(); Player mover = s.players().get(0), rival = s.players().get(1);
        mover.pieces().get(0).setProgress(10);
        Square blockSquare = s.board().atProgress(mover.color(), 14);
        int rivalProgress = s.board().sharedPath(rival.color()).indexOf(blockSquare);
        rival.pieces().get(0).setProgress(rivalProgress); rival.pieces().get(1).setProgress(rivalProgress);
        TurnManager t = turns(s, fixed(DiceKind.BOOST, 4, 3));
        t.roll();
        assertTrue(t.selectPiece(0, 0).accepted());
        assertEquals(13, piece(s, 0).progress(), "8 steps would cross the block, so the piece stops just before it");
    }

    @Test void thirdSixIsCountedOnTheStepDieOnly() {
        GameState s = state();
        TurnManager t = turns(s, fixed(DiceKind.ULTRABOOST, 6, 1, 6, 1, 6, 6));
        t.roll(); t.selectPiece(0, 0);
        t.roll(); t.selectPiece(0, 1);
        MoveResult third = t.roll();
        assertTrue(third.message().contains("third consecutive 6"), third.message());
        assertEquals(1, s.currentPlayerIndex());
    }

    @Test void boostFaceSixIsNotARuleOfSix() {
        GameState s = state(); piece(s, 0).setProgress(10);
        TurnManager t = turns(s, fixed(DiceKind.ULTRABOOST, 2, 6));
        t.roll(); t.selectPiece(0, 0);
        assertEquals(20, piece(s, 0).progress());
        assertEquals(1, s.currentPlayerIndex(), "only a 6 on the step die grants another roll");
    }

    @Test void snapshotAndMessageReportBothDice() {
        GameState s = state(); piece(s, 0).setProgress(10);
        TurnManager t = turns(s, fixed(DiceKind.BOOST, 4, 3));
        assertEquals(DiceKind.BOOST, t.snapshot().diceKind());
        assertNull(t.snapshot().lastDice());
        MoveResult result = t.roll();
        GameSnapshot snap = t.snapshot();
        assertEquals(new DiceRoll(DiceKind.BOOST, 4, 3), snap.lastDice());
        assertEquals(4, snap.lastRoll());
        assertTrue(result.message().contains("rolled 4 and Boost 3 (4 x 2 = 8)"), result.message());
    }

    @Test void invalidDiceChangeNothing() {
        GameState s = state();
        DiceStrategy broken = new DiceStrategy() {
            @Override public DiceKind kind() { return DiceKind.BOOST; }
            @Override public DiceRoll roll() { return new DiceRoll(DiceKind.BOOST, 2, 5); }
        };
        TurnManager t = turns(s, broken);
        MoveResult result = t.roll();
        assertFalse(result.accepted());
        assertTrue(result.message().contains("invalid"), result.message());
        assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase());
        assertNull(t.snapshot().lastDice());
    }

    @Test void easyGameKeepsTheStandardDice() {
        GameState s = state();
        TurnManager t = ModelTest.turns(s, 6);
        assertEquals(DiceKind.STANDARD, t.snapshot().diceKind());
        t.roll();
        assertEquals(DiceRoll.standard(6), t.snapshot().lastDice());
    }
}
