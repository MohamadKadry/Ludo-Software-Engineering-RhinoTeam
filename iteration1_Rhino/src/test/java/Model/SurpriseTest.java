package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Surprise squares (Ludo V2, page 3): chances 10/10/10/30/30/10 and each outcome's effect. */
class SurpriseTest {
    // ---------------------------------------------------------------- the chances

    @Test void chancesAreExactlyTheSpecPercentages() {
        Map<SurpriseOutcome, Integer> count = new EnumMap<>(SurpriseOutcome.class);
        for (int n = 0; n < 100; n++) count.merge(SurpriseDeck.outcomeFor(n), 1, Integer::sum);
        assertEquals(Map.of(SurpriseOutcome.TO_FINISH, 10, SurpriseOutcome.OPPONENT_BACK, 10, SurpriseOutcome.TO_CASTLE, 10,
            SurpriseOutcome.BACK_THREE, 30, SurpriseOutcome.LOSE_NEXT_TURN, 30, SurpriseOutcome.EXTRA_ULTRA_TURN, 10), count);
        assertEquals(100, Arrays.stream(SurpriseOutcome.values()).mapToInt(SurpriseOutcome::percent).sum());
    }

    @Test void randomDrawsMatchTheChances() {
        SurpriseDeck deck = new SurpriseDeck(new Random(2026));
        int draws = 200_000; Map<SurpriseOutcome, Integer> count = new EnumMap<>(SurpriseOutcome.class);
        for (int i = 0; i < draws; i++) count.merge(deck.draw(), 1, Integer::sum);
        for (SurpriseOutcome o : SurpriseOutcome.values())
            assertEquals(o.percent() / 100.0, count.get(o) / (double) draws, 0.005, o + " came up " + count.get(o) + " times");
    }

    @Test void outOfRangeNumbersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> SurpriseDeck.outcomeFor(-1));
        assertThrows(IllegalArgumentException.class, () -> SurpriseDeck.outcomeFor(100));
    }

    // ---------------------------------------------------------------- the effects

    static final Map<SurpriseOutcome, Integer> NUMBER = Map.of(SurpriseOutcome.TO_FINISH, 0, SurpriseOutcome.OPPONENT_BACK, 10,
        SurpriseOutcome.TO_CASTLE, 20, SurpriseOutcome.BACK_THREE, 30, SurpriseOutcome.LOSE_NEXT_TURN, 60, SurpriseOutcome.EXTRA_ULTRA_TURN, 90);

    /** A 2-player Medium game where Green (player 0) has piece 0 three squares before a surprise square. */
    static final class Scene {
        final GameState state;
        final Board board;
        final int surprise;   // Green's progress on the surprise square
        Scene() {
            for (long seed = 0; ; seed++) {   // the first real Medium board with a suitable surprise square
                GameState g = GameFactory.create(List.of(new PlayerSpec("Green", PlayerColor.GREEN), new PlayerSpec("Blue", PlayerColor.BLUE)),
                    Difficulty.MEDIUM, new Random(seed));
                int found = suitable(g.board());
                if (found > 0) { state = g; board = g.board(); surprise = found; break; }
                assertTrue(seed < 5000, "no suitable board found");
            }
            green(0).setProgress(surprise - 3);
        }
        /** A surprise square with no other surprise within 12 squares, where all nearby squares are on Blue's path too. */
        static int suitable(Board board) {
            List<Square> path = board.sharedPath(PlayerColor.GREEN);
            for (int i = 14; i < path.size() - 14; i++) {
                if (path.get(i).type() != SquareType.SURPRISE) continue;
                boolean plain = true;
                for (int k = i - 12; k <= i + 12; k++) {
                    if (k != i && path.get(k).type() == SquareType.SURPRISE) plain = false;
                    if (board.sharedPath(PlayerColor.BLUE).indexOf(path.get(k)) < 0) plain = false;
                }
                if (plain) return i;
            }
            return -1;
        }
        Piece green(int k) { return state.players().get(0).pieces().get(k); }
        Piece blue(int k) { return state.players().get(1).pieces().get(k); }
        int blueAt(int greenProgress) {   // Blue's progress on the square where Green's progress is greenProgress
            return board.sharedPath(PlayerColor.BLUE).indexOf(board.atProgress(PlayerColor.GREEN, greenProgress));
        }
        /** Dice: each roll is a Boost roll with multiplier x1 (face 2), so the step die value is the move. */
        TurnManager turns(SurpriseOutcome outcome, int surpriseDie, int... steps) {
            int[] pairs = new int[steps.length * 2];
            for (int i = 0; i < steps.length; i++) { pairs[2 * i] = steps[i]; pairs[2 * i + 1] = 2; }
            return new TurnManager(state, BoostDiceTest.fixed(DiceKind.BOOST, pairs),
                BoostDiceTest.fixed(DiceKind.ULTRABOOST, 2, 3, 6, 6, 6, 6), () -> surpriseDie,
                new SurpriseDeck(n -> NUMBER.get(outcome)), new MovementService(), new GameClock(() -> 0L));
        }
    }

    @ParameterizedTest @EnumSource(SurpriseOutcome.class)
    void landingOnASurpriseSquareDrawsASurprise(SurpriseOutcome outcome) {
        Scene s = new Scene(); s.blue(0).setProgress(5);
        TurnManager t = s.turns(outcome, 4, 3, 1);
        t.roll();
        MoveResult r = t.selectPiece(0, 0);
        assertTrue(r.message().contains("Surprise!"), r.message());
        assertEquals(outcome, t.snapshot().lastSurprise());
    }

    @Test void toFinishPutsThePieceOnTheLastSquare() {
        Scene s = new Scene(); TurnManager t = s.turns(SurpriseOutcome.TO_FINISH, 1, 3);
        t.roll(); t.selectPiece(0, 0);
        assertEquals(s.board.finishProgress(PlayerColor.GREEN), s.green(0).progress());
    }

    @Test void toFinishWithTheLastPieceRanksThePlayer() {
        Scene s = new Scene();
        for (int k = 1; k < 4; k++) s.green(k).setProgress(s.board.finishProgress(PlayerColor.GREEN));
        TurnManager t = s.turns(SurpriseOutcome.TO_FINISH, 1, 3);
        t.roll(); MoveResult r = t.selectPiece(0, 0);
        assertEquals(List.of(0, 1), s.state.ranking());
        assertTrue(r.message().contains("Match complete"), r.message());
    }

    @Test void toCastleSendsThePieceHome() {
        Scene s = new Scene(); TurnManager t = s.turns(SurpriseOutcome.TO_CASTLE, 1, 3);
        t.roll(); t.selectPiece(0, 0);
        assertTrue(s.green(0).inCastle());
    }

    @Test void backThreeMovesThreeSquaresBack() {
        Scene s = new Scene(); TurnManager t = s.turns(SurpriseOutcome.BACK_THREE, 1, 3);
        t.roll(); t.selectPiece(0, 0);
        assertEquals(s.surprise - 3, s.green(0).progress());
    }

    @Test void backThreeStopsBeforeADoubleBlock() {
        Scene s = new Scene();
        int block = s.blueAt(s.surprise - 2);
        s.blue(0).setProgress(block); s.blue(1).setProgress(block);
        s.green(0).setProgress(s.surprise - 1);
        TurnManager t = s.turns(SurpriseOutcome.BACK_THREE, 1, 1);
        t.roll(); MoveResult r = t.selectPiece(0, 0);
        assertEquals(s.surprise - 1, s.green(0).progress(), "a block right behind stops the move back: " + r.message());
    }

    @Test void backThreeCapturesASingleOpponentLikeAnyLanding() {
        Scene s = new Scene();
        int there = s.blueAt(s.surprise - 3);
        if (s.board.atProgress(PlayerColor.GREEN, s.surprise - 3).isProtected()) return;   // only checkable on an unprotected square
        s.green(0).setProgress(s.surprise - 1); s.blue(0).setProgress(there);
        TurnManager t = s.turns(SurpriseOutcome.BACK_THREE, 1, 1);
        t.roll(); t.selectPiece(0, 0);
        assertTrue(s.blue(0).inCastle());
    }

    @Test void loseNextTurnSkipsThePlayersNextTurn() {
        Scene s = new Scene(); s.blue(0).setProgress(5);
        TurnManager t = s.turns(SurpriseOutcome.LOSE_NEXT_TURN, 1, 3, 1, 1);
        t.roll(); t.selectPiece(0, 0);
        assertEquals(1, t.snapshot().currentPlayer());
        assertEquals(List.of(0), t.snapshot().losesNextTurn());
        t.roll(); MoveResult r = t.selectPiece(1, 0);
        assertEquals(1, t.snapshot().currentPlayer(), "Green's turn is skipped, so Blue plays again");
        assertTrue(r.message().contains("Green loses this turn"), r.message());
        assertEquals(List.of(), t.snapshot().losesNextTurn());
        t.roll(); t.selectPiece(1, 0);
        assertEquals(0, t.snapshot().currentPlayer(), "only one turn is lost");
    }

    @Test void loseNextTurnAfterASixCancelsTheBonusRollAndSkipsTheNextTurnToo() {
        Scene s = new Scene(); s.green(0).setProgress(s.surprise - 6); s.blue(0).setProgress(5);
        TurnManager t = s.turns(SurpriseOutcome.LOSE_NEXT_TURN, 1, 6, 1, 1, 1);
        t.roll(); MoveResult r = t.selectPiece(0, 0);
        assertEquals(1, t.snapshot().currentPlayer(), "the 6 bonus roll is cancelled: " + r.message());
        assertTrue(r.message().contains("cancelled"), r.message());
        assertEquals(List.of(0), t.snapshot().losesNextTurn(), "and Green's next regular turn is lost as well");
        t.roll(); MoveResult blue = t.selectPiece(1, 0);
        assertEquals(1, t.snapshot().currentPlayer(), "Green's next turn is skipped, so Blue plays again");
        assertTrue(blue.message().contains("Green loses this turn"), blue.message());
        t.roll(); t.selectPiece(1, 0);
        assertEquals(0, t.snapshot().currentPlayer(), "after that Green plays again");
    }

    @Test void extraTurnUsesUltraBoostRightAway() {
        Scene s = new Scene(); s.blue(0).setProgress(5);
        TurnManager t = s.turns(SurpriseOutcome.EXTRA_ULTRA_TURN, 1, 3, 1);
        t.roll(); t.selectPiece(0, 0);
        assertEquals(0, t.snapshot().currentPlayer());
        assertTrue(t.snapshot().bonusRollNext());
        assertEquals(DiceKind.ULTRABOOST, t.snapshot().diceKind());
        t.roll();
        assertEquals(new DiceRoll(DiceKind.ULTRABOOST, 2, 3), t.snapshot().lastDice());
        int before = s.green(0).progress();
        t.selectPiece(0, 0);
        assertEquals(before + 4, s.green(0).progress(), "2 x 2 on the shared route");
        assertEquals(1, t.snapshot().currentPlayer(), "no 6 was pending, so the turn passes");
    }

    @Test void extraTurnIgnoresHowManySixesWereRolled() {
        Scene s = new Scene(); s.green(0).setProgress(s.surprise - 12); s.blue(0).setProgress(5);
        TurnManager t = new TurnManager(s.state, BoostDiceTest.fixed(DiceKind.BOOST, 6, 2, 6, 2, 1, 2),
            BoostDiceTest.fixed(DiceKind.ULTRABOOST, 6, 6), () -> 1,
            new SurpriseDeck(n -> NUMBER.get(SurpriseOutcome.EXTRA_ULTRA_TURN)), new MovementService(), new GameClock(() -> 0L));
        t.roll(); t.selectPiece(0, 0);   // first 6
        t.roll(); t.selectPiece(0, 0);   // second 6, lands on the surprise
        assertTrue(t.snapshot().bonusRollNext());
        MoveResult bonus = t.roll();       // a 6 on the bonus roll is not a "third six"
        assertFalse(bonus.message().contains("third"), bonus.message());
        assertEquals(TurnPhase.AWAITING_SELECTION, t.snapshot().phase());
        t.selectPiece(0, 0);
        assertEquals(0, t.snapshot().currentPlayer(), "the earlier 6 still grants its roll");
    }

    @Test void aSixOnTheExtraUltraBoostRollGivesAnotherRollWithTheLevelDice() {
        Scene s = new Scene(); s.green(0).setProgress(s.surprise - 3); s.blue(0).setProgress(5);
        // Medium game: step dice 3 (lands on the surprise), then the extra UltraBoost roll is 6 x 1 = 6,
        // then the next roll uses the Boost dice again.
        TurnManager t = new TurnManager(s.state, BoostDiceTest.fixed(DiceKind.BOOST, 3, 2, 1, 2, 1, 2),
            BoostDiceTest.fixed(DiceKind.ULTRABOOST, 6, 2), () -> 1,
            new SurpriseDeck(n -> NUMBER.get(SurpriseOutcome.EXTRA_ULTRA_TURN)), new MovementService(), new GameClock(() -> 0L));
        t.roll(); t.selectPiece(0, 0);
        assertTrue(t.snapshot().bonusRollNext());
        t.roll();
        assertEquals(DiceKind.ULTRABOOST, t.snapshot().lastDice().kind());
        MoveResult r = t.selectPiece(0, 0);
        assertEquals(0, t.snapshot().currentPlayer(), "a 6 on the extra roll gives another roll: " + r.message());
        assertFalse(t.snapshot().bonusRollNext());
        assertEquals(DiceKind.BOOST, t.snapshot().diceKind(), "the next roll uses the level's own dice");
        t.roll();
        assertEquals(DiceKind.BOOST, t.snapshot().lastDice().kind());
    }

    @Test void aSixOnTheExtraRollStillGivesAnotherRollWhenNoPieceCanMove() {
        Scene s = new Scene(); s.blue(0).setProgress(5);
        for (int k = 1; k < 4; k++) s.green(k).setProgress(s.board.finishProgress(PlayerColor.GREEN));
        s.green(0).setProgress(s.board.finishProgress(PlayerColor.GREEN) - 2);
        TurnManager t = new TurnManager(s.state, BoostDiceTest.fixed(DiceKind.BOOST, 1, 2),
            BoostDiceTest.fixed(DiceKind.ULTRABOOST, 6, 6), () -> 1,
            new SurpriseDeck(n -> NUMBER.get(SurpriseOutcome.EXTRA_ULTRA_TURN)), new MovementService(), new GameClock(() -> 0L));
        // Start the surprise extra roll directly (no board place lands on a surprise this close to the finish).
        // The piece is 2 from its finish, so UltraBoost 6 x 5 = 30 cannot move, but the 6 must still keep the turn.
        java.lang.reflect.Field f;
        try { f = TurnManager.class.getDeclaredField("bonusRollNext"); f.setAccessible(true); f.setBoolean(t, true); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        MoveResult r = t.roll();
        assertTrue(r.message().contains("no piece can move"), r.message());
        assertEquals(0, t.snapshot().currentPlayer(), "the 6 on the extra roll still gives another roll");
        assertEquals(DiceKind.BOOST, t.snapshot().diceKind());
    }

    @Test void opponentBackLetsThePlayerChooseAPieceAndMovesItHalfTheRollRoundedUp() {
        Scene s = new Scene();
        int blueStart = s.blueAt(s.surprise + 6); s.blue(0).setProgress(blueStart); s.blue(2).setProgress(0);
        TurnManager t = s.turns(SurpriseOutcome.OPPONENT_BACK, 5, 3);
        t.roll(); MoveResult r = t.selectPiece(0, 0);
        assertEquals(TurnPhase.AWAITING_SURPRISE_TARGET, t.snapshot().phase(), r.message());
        assertEquals(List.of(new PieceRef(1, 0)), t.snapshot().surpriseTargets(), "castle and start-square pieces cannot go back");
        assertFalse(t.roll().accepted());
        assertFalse(t.selectPiece(0, 1).accepted(), "own pieces are not targets");
        MoveResult done = t.selectPiece(1, 0);
        assertTrue(done.accepted(), done.message());
        assertEquals(blueStart - 3, s.blue(0).progress(), "a roll of 5 sends it back 3 (half, rounded up)");
        assertEquals(1, t.snapshot().currentPlayer());
    }

    @Test void opponentBackWithNoPiecesOnTheBoardDoesNothing() {
        Scene s = new Scene(); TurnManager t = s.turns(SurpriseOutcome.OPPONENT_BACK, 4, 3);
        t.roll(); MoveResult r = t.selectPiece(0, 0);
        assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase());
        assertTrue(r.message().contains("no opponent piece can be sent back"), r.message());
    }

    @Test void halfRollRoundsUp() {
        for (int roll = 1; roll <= 6; roll++) {
            Scene s = new Scene(); int at = s.blueAt(s.surprise + 6); s.blue(0).setProgress(at);
            TurnManager t = s.turns(SurpriseOutcome.OPPONENT_BACK, roll, 3);
            t.roll(); t.selectPiece(0, 0); t.selectPiece(1, 0);
            assertEquals(at - (roll + 1) / 2, s.blue(0).progress(), "roll " + roll);
        }
    }

    @Test void surpriseSquaresProtectFromCapture() {
        assertTrue(SquareType.SURPRISE.protectsFromCapture());
    }
}
