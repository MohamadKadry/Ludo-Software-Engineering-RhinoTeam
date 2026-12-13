package Model;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Iteration 3 rule fixes from the teacher's answers (forum and ANSWERS file):
 * a square reached by a question or surprise move takes effect too, the castle exit does not hide a partial move,
 * and a piece on its home path is never sent back.
 */
class RulesFixTest {

    static final List<PlayerSpec> GREEN_BLUE = List.of(new PlayerSpec("Green", PlayerColor.GREEN), new PlayerSpec("Blue", PlayerColor.BLUE));

    /** The first board of this level where {@code where} finds the squares a test needs (null: try the next board). */
    static <T> T board(Difficulty level, Function<GameState, T> where) {
        for (long seed = 0; seed < 5000; seed++) {
            GameState g = GameFactory.create(GREEN_BLUE, level, new Random(seed));
            T found = where.apply(g);
            if (found != null) return found;
        }
        throw new AssertionError("no suitable board found");
    }

    static boolean plain(Square s) { return s.type() != SquareType.QUESTION && s.type() != SquareType.SURPRISE; }

    /** Each step value is the move (Boost multiplier x1); questions answered from the built-in bank. */
    static TurnManager turns(GameState g, IntUnaryOperator deck, int surpriseDie, int... steps) {
        int[] pairs = new int[steps.length * 2];
        for (int i = 0; i < steps.length; i++) { pairs[2 * i] = steps[i]; pairs[2 * i + 1] = 2; }
        return new TurnManager(g, BoostDiceTest.fixed(DiceKind.BOOST, pairs), BoostDiceTest.fixed(DiceKind.ULTRABOOST, 2, 3, 2, 3),
            () -> surpriseDie, new SurpriseDeck(deck), new QuestionService(QuestionFlowTest.bank(), new Random(1)),
            new MovementService(), new GameClock(() -> 0L));
    }

    /** A deck that draws these outcomes in order (the last one again after that). */
    static IntUnaryOperator deck(SurpriseOutcome... outcomes) {
        int[] next = {0};
        return n -> SurpriseTest.NUMBER.get(outcomes[Math.min(next[0]++, outcomes.length - 1)]);
    }

    static Piece piece(GameState g, int player, int k) { return g.players().get(player).pieces().get(k); }

    // ------------------------------------------------------------------ squares reached by a second move

    @Test void aRightAnswerThatReachesASurpriseSquareDrawsTheSurprise() {
        record Spot(GameState g, int question, int surprise) { }
        Spot spot = board(Difficulty.HARD, g -> {
            List<Square> path = g.board().sharedPath(PlayerColor.GREEN);
            for (int i = 8; i < path.size() - 8; i++) {
                Square q = path.get(i);
                if (q.type() != SquareType.QUESTION) continue;
                int n = QuestionEffect.steps(q.questionDifficulty(), true);
                boolean clear = plain(path.get(i - 3)) && plain(path.get(i - 2)) && plain(path.get(i - 1));
                for (int k = i + 1; k < i + n; k++) clear &= plain(path.get(k));
                if (clear && path.get(i + n).type() == SquareType.SURPRISE) return new Spot(g, i, i + n);
            }
            return null;
        });
        GameState g = spot.g();
        piece(g, 0, 0).setProgress(spot.question() - 3);
        TurnManager t = turns(g, deck(SurpriseOutcome.LOSE_NEXT_TURN), 1, 3, 1);
        t.roll(); t.selectPiece(0, 0);
        Question q = t.snapshot().question();
        assertNotNull(q, "the question square asks a question");
        MoveResult r = t.answer(q.id(), q.correctIndex());
        assertEquals(spot.surprise(), piece(g, 0, 0).progress());
        assertEquals(SurpriseOutcome.LOSE_NEXT_TURN, t.snapshot().lastSurprise(), "the surprise square takes effect: " + r.message());
        assertEquals(List.of(0), t.snapshot().losesNextTurn());
    }

    @Test void goingBackThreeOntoAQuestionSquareAsksTheQuestion() {
        record Spot(GameState g, int surprise) { }
        Spot spot = board(Difficulty.HARD, g -> {
            List<Square> path = g.board().sharedPath(PlayerColor.GREEN);
            for (int i = 8; i < path.size() - 4; i++)
                if (path.get(i).type() == SquareType.SURPRISE && path.get(i - 3).type() == SquareType.QUESTION
                        && plain(path.get(i - 4)) && plain(path.get(i - 2)) && plain(path.get(i - 1))) return new Spot(g, i);
            return null;
        });
        GameState g = spot.g();
        piece(g, 0, 0).setProgress(spot.surprise() - 4);
        TurnManager t = turns(g, deck(SurpriseOutcome.BACK_THREE), 1, 4, 1);
        t.roll(); MoveResult r = t.selectPiece(0, 0);
        assertEquals(spot.surprise() - 3, piece(g, 0, 0).progress(), r.message());
        assertEquals(TurnPhase.AWAITING_ANSWER, t.snapshot().phase(), "the question square takes effect: " + r.message());
        assertNotNull(t.snapshot().question());
        assertEquals(0, t.snapshot().currentPlayer(), "still Green's turn until the answer");
    }

    /** Green lands on a surprise; Blue's piece sits 3 squares past a special square of the wanted type on Blue's path. */
    record Chain(GameState g, int greenSurprise, int blueAt) { }
    static Chain chain(SquareType blueLands) {
        return board(Difficulty.HARD, g -> {
            List<Square> green = g.board().sharedPath(PlayerColor.GREEN), blue = g.board().sharedPath(PlayerColor.BLUE);
            int gs = -1;
            for (int i = 6; i < green.size() - 2 && gs < 0; i++)
                if (green.get(i).type() == SquareType.SURPRISE && plain(green.get(i - 4)) && plain(green.get(i - 3))
                        && plain(green.get(i - 2)) && plain(green.get(i - 1))) gs = i;
            if (gs < 0) return null;
            List<Square> greenWalk = green.subList(gs - 4, gs + 1);
            for (int b = 8; b < blue.size() - 6; b++) {
                if (blue.get(b - 3).type() != blueLands || !plain(blue.get(b)) || !plain(blue.get(b - 1)) || !plain(blue.get(b - 2))) continue;
                boolean apart = true;
                for (int k = b - 3; k <= b + 3; k++) if (greenWalk.contains(blue.get(k))) apart = false;
                if (apart) return new Chain(g, gs, b);
            }
            return null;
        });
    }

    @Test void anOpponentSentBackOntoAQuestionSquareAnswersIt() {
        Chain c = chain(SquareType.QUESTION);
        GameState g = c.g();
        piece(g, 0, 0).setProgress(c.greenSurprise() - 4);
        piece(g, 1, 0).setProgress(c.blueAt());
        TurnManager t = turns(g, deck(SurpriseOutcome.OPPONENT_BACK), 6, 4, 1);   // surprise die 6: back 3
        t.roll(); t.selectPiece(0, 0);
        assertEquals(TurnPhase.AWAITING_SURPRISE_TARGET, t.snapshot().phase());
        MoveResult r = t.selectPiece(1, 0);
        assertEquals(c.blueAt() - 3, piece(g, 1, 0).progress());
        assertEquals(TurnPhase.AWAITING_ANSWER, t.snapshot().phase(), r.message());
        assertTrue(r.message().contains("Question for Blue"), r.message());
        Question q = t.snapshot().question();
        int n = QuestionEffect.steps(q.difficulty(), true);
        r = t.answer(q.id(), q.correctIndex());
        assertEquals(1, t.snapshot().lastAnswer().playerId(), "Blue answered");
        assertEquals(c.blueAt() - 3 + n, piece(g, 1, 0).progress(), "Blue's piece moved: " + r.message());
        assertEquals(1, t.snapshot().currentPlayer(), "Green rolled no 6, so the turn passes to Blue as usual");
    }

    @Test void anOpponentSentBackOntoASurpriseGetsTheExtraUltraBoostTurnOnTheirNextTurn() {
        Chain c = chain(SquareType.SURPRISE);
        GameState g = c.g();
        piece(g, 0, 0).setProgress(c.greenSurprise() - 4);
        piece(g, 1, 0).setProgress(c.blueAt());
        TurnManager t = turns(g, deck(SurpriseOutcome.OPPONENT_BACK, SurpriseOutcome.EXTRA_ULTRA_TURN), 6, 4, 1);
        t.roll(); t.selectPiece(0, 0);
        MoveResult r = t.selectPiece(1, 0);
        assertEquals(SurpriseOutcome.EXTRA_ULTRA_TURN, t.snapshot().lastSurprise(), r.message());
        assertEquals(1, t.snapshot().currentPlayer());
        assertTrue(t.snapshot().bonusRollNext(), "Blue starts its turn with the UltraBoost roll");
        assertEquals(DiceKind.ULTRABOOST, t.snapshot().diceKind());
    }

    // ------------------------------------------------------------------ castle exit next to a partial move

    @Test void withASixThePlayerMayChooseTheCastleExitOrThePartialMove() {
        GameState g = GameFactory.create(GREEN_BLUE, Difficulty.EASY, new Random(1));
        Board b = g.board();
        piece(g, 0, 0).setProgress(5);
        int blockAt = b.sharedPath(PlayerColor.BLUE).indexOf(b.atProgress(PlayerColor.GREEN, 8));
        piece(g, 1, 0).setProgress(blockAt); piece(g, 1, 1).setProgress(blockAt);   // Blue Double Block 3 squares ahead
        MovementService m = new MovementService();
        assertEquals(List.of(0, 1, 2, 3), m.availablePieces(g, 0, 6), "the blocked piece and the castle pieces");
        assertTrue(m.move(g, 0, 0, 6).accepted());
        assertEquals(7, piece(g, 0, 0).progress(), "the partial move stops before the block");
    }

    @Test void aFullMoveStillHidesThePartialOne() {
        GameState g = GameFactory.create(GREEN_BLUE, Difficulty.EASY, new Random(1));
        Board b = g.board();
        piece(g, 0, 0).setProgress(5); piece(g, 0, 1).setProgress(20);
        int blockAt = b.sharedPath(PlayerColor.BLUE).indexOf(b.atProgress(PlayerColor.GREEN, 8));
        piece(g, 1, 0).setProgress(blockAt); piece(g, 1, 1).setProgress(blockAt);
        assertEquals(List.of(1, 2, 3), new MovementService().availablePieces(g, 0, 6), "piece 1 can move fully, so piece 0's partial move is not offered");
    }

    // ------------------------------------------------------------------ home path

    @Test void aPieceOnItsHomePathCannotBeSentBack() {
        SurpriseTest.Scene s = new SurpriseTest.Scene();
        s.blue(0).setProgress(s.board.sharedLength(PlayerColor.BLUE) + 1);   // on Blue's home path
        s.blue(1).setProgress(5);
        TurnManager t = s.turns(SurpriseOutcome.OPPONENT_BACK, 6, 3, 1);
        t.roll(); t.selectPiece(0, 0);
        assertEquals(List.of(new PieceRef(1, 1)), t.snapshot().surpriseTargets());
    }
}
