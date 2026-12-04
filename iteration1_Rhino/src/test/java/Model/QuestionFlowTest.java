package Model;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Question squares during play (V2 "Questions"): ask by the square's level, wait for the answer, apply the effect once. */
class QuestionFlowTest {

    /** A 2-player Hard game (it has question squares of every level) where Green (player 0) has piece 0 three squares before a question square of a known level. */
    static final class Scene {
        final GameState state;
        final Board board;
        final int square;           // Green's progress on the question square
        final Difficulty level;
        Scene(Difficulty wanted) {
            for (long seed = 0; ; seed++) {
                GameState g = GameFactory.create(List.of(new PlayerSpec("Green", PlayerColor.GREEN), new PlayerSpec("Blue", PlayerColor.BLUE)),
                    Difficulty.HARD, new Random(seed));
                int found = suitable(g.board(), wanted);
                if (found > 0) { state = g; board = g.board(); square = found; level = wanted; break; }
                assertTrue(seed < 5000, "no suitable board found");
            }
            green(0).setProgress(square - 3);
        }
        /** A question square of the level with plain squares (no question/surprise) for 6 squares on each side. */
        static int suitable(Board board, Difficulty wanted) {
            List<Square> path = board.sharedPath(PlayerColor.GREEN);
            for (int i = 10; i < path.size() - 10; i++) {
                Square s = path.get(i);
                if (s.type() != SquareType.QUESTION || s.questionDifficulty() != wanted) continue;
                boolean plain = true;
                for (int k = i - 6; k <= i + 6; k++)
                    if (k != i && (path.get(k).type() == SquareType.QUESTION || path.get(k).type() == SquareType.SURPRISE)) plain = false;
                if (plain) return i;
            }
            return -1;
        }
        Piece green(int k) { return state.players().get(0).pieces().get(k); }
        /** Boost dice whose multiplier is x1 (face 2), so each step value is the move. Questions on. */
        TurnManager turns(int... steps) {
            int[] pairs = new int[steps.length * 2];
            for (int i = 0; i < steps.length; i++) { pairs[2 * i] = steps[i]; pairs[2 * i + 1] = 2; }
            return new TurnManager(state, BoostDiceTest.fixed(DiceKind.BOOST, pairs), BoostDiceTest.fixed(DiceKind.ULTRABOOST, 2, 3),
                () -> 1, new SurpriseDeck(n -> 50), new QuestionService(bank(), new Random(1)), new MovementService(), new GameClock(() -> 0L));
        }
    }
    static QuestionBank bank() { return new QuestionBank(QuestionCatalog.builtIn()); }
    static int wrong(Question q) { return (q.correctIndex() + 1) % 4; }

    @Test void landingOnAQuestionSquareAsksAQuestionOfThatLevelAndWaits() {
        for (Difficulty level : Difficulty.values()) {
            Scene s = new Scene(level);
            TurnManager t = s.turns(3, 1);
            t.roll(); t.selectPiece(0, 0);
            GameSnapshot snap = t.snapshot();
            assertEquals(TurnPhase.AWAITING_ANSWER, snap.phase());
            assertNotNull(snap.question());
            assertEquals(level, snap.question().difficulty(), "the question matches the square's level");
            assertTrue(snap.message().contains("Question!"));
            assertFalse(t.roll().accepted(), "no roll before the answer");
            assertFalse(t.selectPiece(0, 1).accepted(), "no other move before the answer");
            assertEquals(0, snap.currentPlayer(), "still the same player's turn");
        }
    }

    @Test void aRightAnswerMovesForwardAndAWrongOneBackByTheLevel() {
        Map<Difficulty, Integer> steps = Map.of(Difficulty.EASY, 1, Difficulty.MEDIUM, 2, Difficulty.HARD, 3);
        for (Difficulty level : Difficulty.values()) {
            for (boolean right : new boolean[]{true, false}) {
                Scene s = new Scene(level);
                TurnManager t = s.turns(3, 1);
                t.roll(); t.selectPiece(0, 0);
                Question q = t.snapshot().question();
                MoveResult r = t.answer(q.id(), right ? q.correctIndex() : wrong(q));
                assertTrue(r.accepted(), r.message());
                int n = steps.get(level);
                assertEquals(s.square + (right ? n : -n), s.green(0).progress(), level + " " + (right ? "right" : "wrong"));
                GameSnapshot snap = t.snapshot();
                assertEquals(right, snap.lastAnswer().correct());
                assertEquals(right ? n : -n, snap.lastAnswer().moved());
                assertNull(snap.question());
                assertEquals(1, snap.currentPlayer(), "the turn passes on (no 6 was rolled)");
                assertTrue(r.message().startsWith(right ? "Right!" : "Wrong."));
                if (!right) assertTrue(r.message().contains(q.options().get(q.correctIndex())), "a wrong answer shows the right one");
            }
        }
    }

    @Test void theEffectIsAppliedOnlyOnce() {
        Scene s = new Scene(Difficulty.HARD);
        TurnManager t = s.turns(3, 1);
        t.roll(); t.selectPiece(0, 0);
        Question q = t.snapshot().question();
        assertFalse(t.answer("not-this-one", q.correctIndex()).accepted());
        assertFalse(t.answer(q.id(), 7).accepted());
        assertTrue(t.answer(q.id(), q.correctIndex()).accepted());
        int after = s.green(0).progress();
        assertFalse(t.answer(q.id(), q.correctIndex()).accepted(), "a second answer is refused");
        assertEquals(after, s.green(0).progress());
    }

    @Test void aSixBeforeTheQuestionStillGivesAnotherRoll() {
        Scene s = new Scene(Difficulty.MEDIUM);
        s.green(0).setProgress(s.square - 6);
        TurnManager t = s.turns(6, 1);
        t.roll(); t.selectPiece(0, 0);
        Question q = t.snapshot().question();
        t.answer(q.id(), wrong(q));
        assertEquals(0, t.snapshot().currentPlayer(), "Green rolls again after the 6");
        assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase());
    }

    @Test void withoutAQuestionBankQuestionSquaresAskNothing() {
        Scene s = new Scene(Difficulty.EASY);
        int[] pairs = {3, 2, 1, 2};
        TurnManager t = new TurnManager(s.state, BoostDiceTest.fixed(DiceKind.BOOST, pairs), BoostDiceTest.fixed(DiceKind.ULTRABOOST, 2, 3),
            () -> 1, new SurpriseDeck(n -> 50), new MovementService(), new GameClock(() -> 0L));
        t.roll(); t.selectPiece(0, 0);
        assertEquals(TurnPhase.READY_TO_ROLL, t.snapshot().phase());
        assertEquals(s.square, s.green(0).progress());
    }

    @Test void forwardStopsAtTheFinishAndBeforeADoubleBlock() {
        Scene s = new Scene(Difficulty.HARD);
        MovementService m = new MovementService();
        int finish = s.board.finishProgress(PlayerColor.GREEN);
        s.green(1).setProgress(finish - 1);
        assertEquals(1, m.moveForward(s.state, 0, 1, 3), "it stops on the finish square");
        assertEquals(finish, s.green(1).progress());
        // a Blue Double Block two squares ahead stops the piece before it
        int blue = s.board.sharedPath(PlayerColor.BLUE).indexOf(s.board.atProgress(PlayerColor.GREEN, s.square + 2));
        if (blue > 0) {
            s.state.players().get(1).pieces().get(0).setProgress(blue);
            s.state.players().get(1).pieces().get(1).setProgress(blue);
            s.green(0).setProgress(s.square);
            assertEquals(1, m.moveForward(s.state, 0, 0, 3));
        }
        assertEquals(0, m.moveForward(s.state, 0, 2, 3), "a piece in its castle does not move");
    }

    @Test void aFullHardGameWithQuestionsAlwaysEnds() {
        for (long seed = 1; seed <= 25; seed++) {
            Random r = new Random(seed);
            GameState g = GameFactory.create(List.of(new PlayerSpec("A", PlayerColor.GREEN), new PlayerSpec("B", PlayerColor.YELLOW),
                new PlayerSpec("C", PlayerColor.BLUE)), seed % 2 == 0 ? Difficulty.HARD : Difficulty.MEDIUM, r);
            DiceStrategy dice = DiceStrategy.forDifficulty(seed % 2 == 0 ? Difficulty.HARD : Difficulty.MEDIUM, new RandomDie(r), f -> new RandomDie(f, r));
            TurnManager t = new TurnManager(g, dice, new UltraBoostDiceStrategy(new RandomDie(r), new RandomDie(6, r)), new RandomDie(r),
                new SurpriseDeck(r), new QuestionService(bank(), r), new MovementService(), new GameClock(() -> 0L));
            int asked = 0;
            for (int step = 0; step < 60_000 && !t.snapshot().finished(); step++) {
                GameSnapshot snap = t.snapshot();
                switch (snap.phase()) {
                    case AWAITING_SELECTION -> t.selectPiece(snap.currentPlayer(), snap.availablePieces().get(r.nextInt(snap.availablePieces().size())));
                    case AWAITING_SURPRISE_TARGET -> { PieceRef p = snap.surpriseTargets().get(0); t.selectPiece(p.player(), p.piece()); }
                    case AWAITING_ANSWER -> { asked++; t.answer(snap.question().id(), r.nextInt(4)); }
                    default -> t.roll();
                }
            }
            assertTrue(t.snapshot().finished(), "game " + seed + " should end");
            assertTrue(asked > 0, "questions were asked in game " + seed);
        }
    }
}
