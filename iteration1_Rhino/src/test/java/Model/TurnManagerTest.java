package Model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Iteration 3, T106 (Shadi): unit tests for {@link TurnManager} with fixed dice and fixed surprise outcomes.
 * TM-01 … TM-14 match the rows of the Iteration 3 test report. TM-01 and TM-08 also run the white-box cases
 * WB-S1 and WB-S2; TM-04 and TM-09 run the black-box cases BB-S1 and BB-S2.
 */
class TurnManagerTest {

    // ------------------------------------------------------------------ helpers

    /** A die that returns the given values in order. */
    static Die dice(int... values) {
        Deque<Integer> queue = new ArrayDeque<>();
        for (int v : values) queue.add(v);
        return () -> queue.isEmpty() ? 1 : queue.poll();
    }

    /** An Easy game (standard die only) with the given colours, in seat order. */
    static GameState easy(PlayerColor... colors) {
        List<PlayerSpec> specs = new java.util.ArrayList<>();
        for (PlayerColor c : colors) specs.add(new PlayerSpec(c.label(), c));
        return GameFactory.create(specs, Difficulty.EASY, new Random(1));
    }

    static TurnManager turns(GameState state, int... dieValues) {
        return new TurnManager(state, dice(dieValues), new MovementService(), new GameClock(() -> 0L));
    }

    static Piece piece(GameState s, int player, int piece) { return s.players().get(player).pieces().get(piece); }

    // ------------------------------------------------------------------ rolling and the 6 rule

    @Test @DisplayName("TM-01 A roll of 1-5 with every piece in the castle passes the turn (WB-S1)")
    void noPieceCanMoveWithOneToFivePassesTheTurn() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 4);
        MoveResult r = t.roll();
        assertTrue(r.accepted());
        assertEquals(1, t.snapshot().currentPlayer());
        assertTrue(r.message().contains("no piece can move"), r.message());
    }

    @Test @DisplayName("TM-02 A 6 with no piece able to move still keeps the turn")
    void sixWithNoMovablePieceKeepsTheTurn() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        for (int k = 0; k < 4; k++) piece(s, 0, k).setProgress(s.board().finishProgress(PlayerColor.GREEN) - 1);
        // every piece is one square from its finish: a 6 overshoots, so nothing can move
        TurnManager t = turns(s, 6);
        MoveResult r = t.roll();
        assertTrue(r.message().contains("The 6 still grants another roll"), r.message());
        assertEquals(0, t.snapshot().currentPlayer());
        assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase());
    }

    @Test @DisplayName("TM-03 A 6 releases a piece and gives another roll ")
    void sixReleasesAPieceAndGivesAnotherRoll() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 6);
        t.roll();
        assertEquals(List.of(0, 1, 2, 3), t.snapshot().availablePieces());
        MoveResult r = t.selectPiece(0, 0);
        assertEquals(0, piece(s, 0, 0).progress(), "the piece stands on its start square");
        assertTrue(r.message().contains("The 6 grants another roll"), r.message());
        assertEquals(0, t.snapshot().currentPlayer());
        assertEquals(1, t.snapshot().consecutiveSixes());
    }

    @Test @DisplayName("TM-04 The third consecutive 6 is cancelled and the turn passes (WB-S1, BB-S1)")
    void thirdConsecutiveSixIsCancelled() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 6, 6, 6);
        t.roll(); t.selectPiece(0, 0);          // first 6: piece 0 out
        t.roll(); t.selectPiece(0, 0);          // second 6: piece 0 moves 6
        int before = piece(s, 0, 0).progress();
        MoveResult third = t.roll();
        assertTrue(third.accepted());
        assertTrue(third.message().contains("third consecutive 6"), third.message());
        assertEquals(1, t.snapshot().currentPlayer(), "the turn passes to Blue");
        assertEquals(0, t.snapshot().consecutiveSixes());
        assertEquals(before, piece(s, 0, 0).progress(), "earlier moves stay");
    }

    @Test @DisplayName("TM-05 A roll that is not 6 resets the six count")
    void nonSixResetsTheCount() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        piece(s, 0, 0).setProgress(10);
        TurnManager t = turns(s, 6, 3, /* Blue */ 2, /* Green */ 6, 6, 6);
        t.roll(); t.selectPiece(0, 0);          // 6
        t.roll(); t.selectPiece(0, 0);          // 3: count back to 0, turn passes
        assertEquals(1, t.snapshot().currentPlayer());
        t.roll();                                // Blue 2: nothing can move
        t.roll(); t.selectPiece(0, 0);          // Green 6
        t.roll(); t.selectPiece(0, 0);          // Green 6
        assertEquals(2, t.snapshot().consecutiveSixes(), "the 6 before the 3 is not counted");
        assertEquals(0, t.snapshot().currentPlayer());
    }

    @Test @DisplayName("TM-06 Wrong order is refused and changes nothing")
    void wrongOrderIsRefused() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 6);
        assertFalse(t.selectPiece(0, 0).accepted(), "no selection before rolling");
        t.roll();
        assertFalse(t.roll().accepted(), "no second roll before choosing a piece");
        assertFalse(t.selectPiece(1, 0).accepted(), "a piece of another player cannot be chosen");
        assertEquals(TurnPhase.AWAITING_SELECTION, t.snapshot().phase());
        assertTrue(piece(s, 0, 0).inCastle());
    }

    @Test @DisplayName("TM-07 An impossible die value is refused and the turn stays")
    void invalidDieValueIsRefused() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        TurnManager t = turns(s, 7);
        MoveResult r = t.roll();
        assertFalse(r.accepted());
        assertEquals(0, t.snapshot().currentPlayer());
        assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase());
    }

    // ------------------------------------------------------------------ skipped turns and extra turns (surprises)

    @Test @DisplayName("TM-08 A lost turn is skipped exactly once in a 3-player game (WB-S2)")
    void lostTurnIsSkippedOnceWithThreePlayers() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE);
        TurnManager t = turns(s, 2, 2, 2, 2, 2);
        setLosesNextTurn(t, 1);                  // Yellow lost its next turn on a surprise
        t.roll();                                // Green: nothing can move, turn passes, Yellow is skipped
        assertEquals(2, t.snapshot().currentPlayer(), "Yellow's turn is skipped, Blue plays");
        assertTrue(t.snapshot().message().contains("Yellow loses this turn"), t.snapshot().message());
        assertEquals(List.of(), t.snapshot().losesNextTurn());
        t.roll();                                // Blue
        t.roll();                                // Green
        assertEquals(1, t.snapshot().currentPlayer(), "only one turn is lost: Yellow plays again");
    }

    @Test @DisplayName("TM-09 Losing the next turn after a 6 cancels the extra roll and skips the next turn (BB-S2)")
    void loseNextTurnAfterSixCancelsBonusAndSkips() {
        SurpriseTest.Scene s = new SurpriseTest.Scene();
        s.green(0).setProgress(s.surprise - 6); s.blue(0).setProgress(5);
        TurnManager t = s.turns(SurpriseOutcome.LOSE_NEXT_TURN, 1, 6, 1, 1, 1);
        t.roll(); t.selectPiece(0, 0);
        assertEquals(1, t.snapshot().currentPlayer(), "the 6's extra roll is cancelled");
        assertEquals(List.of(0), t.snapshot().losesNextTurn(), "and Green's next turn is lost");
        t.roll(); t.selectPiece(1, 0);
        assertEquals(1, t.snapshot().currentPlayer(), "Green is skipped, Blue plays again");
    }

    @Test @DisplayName("TM-10 The surprise extra turn uses UltraBoost and is not a third 6")
    void extraUltraBoostTurnIsNotAThirdSix() {
        SurpriseTest.Scene s = new SurpriseTest.Scene();
        s.green(0).setProgress(s.surprise - 12); s.blue(0).setProgress(5);
        TurnManager t = new TurnManager(s.state, BoostDiceTest.fixed(DiceKind.BOOST, 6, 2, 6, 2, 1, 2),
            BoostDiceTest.fixed(DiceKind.ULTRABOOST, 6, 2), () -> 1,
            new SurpriseDeck(n -> SurpriseTest.NUMBER.get(SurpriseOutcome.EXTRA_ULTRA_TURN)), new MovementService(), new GameClock(() -> 0L));
        t.roll(); t.selectPiece(0, 0);           // 6
        t.roll(); t.selectPiece(0, 0);           // 6, lands on the surprise
        assertTrue(t.snapshot().bonusRollNext());
        MoveResult bonus = t.roll();             // UltraBoost 6 x 1
        assertFalse(bonus.message().contains("third"), bonus.message());
        assertEquals(DiceKind.ULTRABOOST, t.snapshot().lastDice().kind());
    }

    @Test @DisplayName("TM-11 A 6 on the UltraBoost extra turn gives another roll with the level's dice")
    void sixOnExtraTurnGivesAnotherNormalRoll() {
        SurpriseTest.Scene s = new SurpriseTest.Scene();
        s.blue(0).setProgress(5);
        TurnManager t = new TurnManager(s.state, BoostDiceTest.fixed(DiceKind.BOOST, 3, 2, 1, 2),
            BoostDiceTest.fixed(DiceKind.ULTRABOOST, 6, 2), () -> 1,
            new SurpriseDeck(n -> SurpriseTest.NUMBER.get(SurpriseOutcome.EXTRA_ULTRA_TURN)), new MovementService(), new GameClock(() -> 0L));
        t.roll(); t.selectPiece(0, 0);           // 3 lands on the surprise
        t.roll(); t.selectPiece(0, 0);           // UltraBoost 6 x 1
        assertEquals(0, t.snapshot().currentPlayer());
        assertEquals(DiceKind.BOOST, t.snapshot().diceKind());
    }

    // ------------------------------------------------------------------ questions and the end of the match

    @Test @DisplayName("TM-12 A question blocks rolling until it is answered")
    void questionBlocksRollingUntilAnswered() {
        QuestionFlowTest.Scene s = new QuestionFlowTest.Scene(Difficulty.MEDIUM);
        TurnManager t = s.turns(3, 1);
        t.roll(); t.selectPiece(0, 0);
        assertEquals(TurnPhase.AWAITING_ANSWER, t.snapshot().phase());
        assertFalse(t.roll().accepted());
        Question q = t.snapshot().question();
        assertTrue(t.answer(q.id(), q.correctIndex()).accepted());
        assertEquals(s.square + 2, s.green(0).progress(), "a right Medium answer moves 2 forward");
        assertEquals(1, t.snapshot().currentPlayer());
    }

    @Test @DisplayName("TM-13 A finished player is skipped in the turn order")
    void finishedPlayerIsSkipped() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE);
        int finish = s.board().finishProgress(PlayerColor.YELLOW);
        for (int k = 0; k < 4; k++) piece(s, 1, k).setProgress(finish);
        s.recordFinisher(s.players().get(1));
        TurnManager t = turns(s, 2, 2);
        t.roll();                                // Green: nothing can move
        assertEquals(2, t.snapshot().currentPlayer(), "Yellow has finished, so Blue plays");
    }

    @Test @DisplayName("TM-14 The last piece home completes the match and play stops")
    void lastPieceCompletesTheMatch() {
        GameState s = easy(PlayerColor.GREEN, PlayerColor.BLUE);
        int finish = s.board().finishProgress(PlayerColor.GREEN);
        for (int k = 1; k < 4; k++) piece(s, 0, k).setProgress(finish);
        piece(s, 0, 0).setProgress(finish - 3);
        TurnManager t = turns(s, 3);
        t.roll();
        MoveResult r = t.selectPiece(0, 0);
        assertTrue(r.message().contains("Match complete"), r.message());
        assertTrue(t.snapshot().finished());
        assertEquals(List.of(0, 1), t.snapshot().ranking(), "Green first, Blue last");
        assertFalse(t.roll().accepted(), "no roll after the match ends");
    }

    /** Puts a player on the lost-turn list, as a LOSE_NEXT_TURN surprise does. */
    static void setLosesNextTurn(TurnManager t, int player) {
        try {
            java.lang.reflect.Field f = TurnManager.class.getDeclaredField("losesNextTurn");
            f.setAccessible(true);
            @SuppressWarnings("unchecked") java.util.Set<Integer> set = (java.util.Set<Integer>) f.get(t);
            set.add(player);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
}
