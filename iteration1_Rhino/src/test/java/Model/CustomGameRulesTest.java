package Model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: a custom game - the players choose the board, question and surprise squares, the timer and the dice. */
class CustomGameRulesTest {
    private static final List<PlayerSpec> PLAYERS = List.of(new PlayerSpec("Worod", PlayerColor.YELLOW), new PlayerSpec("Ayat", PlayerColor.BLUE));

    private static long count(Board board, SquareType type, Difficulty level) {
        return board.route().stream().filter(s -> s.type() == type && (level == null || s.questionDifficulty() == level)).count();
    }

    @Test void theLevelsKeepExactlyTheirOwnBoards() {
        for (Difficulty d : Difficulty.values()) {
            Board before = BoardFactory.forDifficulty(d).createBoard(new Random(77));
            Board now = BoardFactory.create(GameSettings.of(d), new Random(77));
            assertEquals(before.route(), now.route(), d + ": the same squares in the same places as before");
        }
    }

    @Test void theLevelPresetsMatchTheGameRules() {
        assertEquals(new GameSettings(Difficulty.EASY, 0, 0, 0, 0, 0, DiceKind.STANDARD, false), GameSettings.of(Difficulty.EASY));
        assertEquals(new GameSettings(Difficulty.MEDIUM, 2, 2, 2, 2, 60, DiceKind.BOOST, false), GameSettings.of(Difficulty.MEDIUM));
        assertEquals(new GameSettings(Difficulty.HARD, 3, 3, 3, 3, 30, DiceKind.ULTRABOOST, false), GameSettings.of(Difficulty.HARD));
        for (Difficulty d : Difficulty.values()) assertEquals(d.questionSeconds(), GameSettings.of(d).questionSeconds());
    }

    @Test void everyBoardGetsTheChosenSquares() {
        int[][] choices = {{0, 0, 0, 0}, {3, 0, 0, 0}, {0, 3, 1, 2}, {1, 2, 3, 3}, {3, 3, 3, 3}, {2, 0, 1, 1}};
        for (Difficulty board : Difficulty.values())
            for (int[] c : choices)
                for (long seed = 1; seed <= 5; seed++) {
                    GameSettings rules = GameSettings.custom(board, c[0], c[1], c[2], c[3], 0, DiceKind.STANDARD);
                    Board b = GameFactory.create(PLAYERS, rules, new Random(seed)).board();
                    String what = board + " board with " + java.util.Arrays.toString(c);
                    assertEquals(rules.squares(), b.route().size(), what);
                    assertEquals(c[0], count(b, SquareType.QUESTION, Difficulty.EASY), what + ": easy questions");
                    assertEquals(c[1], count(b, SquareType.QUESTION, Difficulty.MEDIUM), what + ": medium questions");
                    assertEquals(c[2], count(b, SquareType.QUESTION, Difficulty.HARD), what + ": hard questions");
                    assertEquals(c[3], count(b, SquareType.SURPRISE, null), what + ": surprises");
                    assertEquals(4 * (board.ordinal() + 1), count(b, SquareType.PROTECTED, null), what + ": safe squares stay as on the level");
                    for (PlayerColor color : PlayerColor.values()) {   // start and arrow squares are never replaced
                        assertEquals(SquareType.START, b.pieceSquare(color, 0).type(), what);
                    }
                }
    }

    @Test void theSameSeedBuildsTheSameCustomBoard() {
        GameSettings rules = GameSettings.custom(Difficulty.EASY, 2, 1, 3, 2, 40, DiceKind.BOOST_ULTRA);
        assertEquals(BoardFactory.create(rules, new Random(9)).route(), BoardFactory.create(rules, new Random(9)).route(),
            "a saved custom game comes back on the same board");
    }

    @Test void choicesOutsideTheLimitsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> GameSettings.custom(Difficulty.EASY, 4, 0, 0, 0, 0, DiceKind.STANDARD));
        assertThrows(IllegalArgumentException.class, () -> GameSettings.custom(Difficulty.EASY, 0, -1, 0, 0, 0, DiceKind.STANDARD));
        assertThrows(IllegalArgumentException.class, () -> GameSettings.custom(Difficulty.EASY, 0, 0, 0, 4, 0, DiceKind.STANDARD));
        assertThrows(IllegalArgumentException.class, () -> GameSettings.custom(Difficulty.EASY, 1, 0, 0, 0, 29, DiceKind.STANDARD));
        assertThrows(IllegalArgumentException.class, () -> GameSettings.custom(Difficulty.EASY, 1, 0, 0, 0, 61, DiceKind.STANDARD));
        assertThrows(NullPointerException.class, () -> GameSettings.custom(null, 0, 0, 0, 0, 0, DiceKind.STANDARD));
        assertThrows(NullPointerException.class, () -> GameSettings.custom(Difficulty.EASY, 0, 0, 0, 0, 0, null));
        for (int s : new int[]{0, 30, 45, 60}) assertEquals(s, GameSettings.custom(Difficulty.EASY, 1, 0, 0, 0, s, DiceKind.STANDARD).questionSeconds());
    }

    @Test void bothExtraDiceAddTheirMultipliers() {
        DiceRoll r = new DiceRoll(DiceKind.BOOST_ULTRA, 4, 3, 6);
        assertEquals(7, r.multiplier(), "(3 - 1) + (6 - 1)");
        assertEquals(28, r.boosted(), "4 x 7");
        assertEquals(0, new DiceRoll(DiceKind.BOOST_ULTRA, 5, 1, 1).boosted(), "both dice on 1: x0");
        assertEquals(42, new DiceRoll(DiceKind.BOOST_ULTRA, 6, 3, 6).boosted(), "the longest move");
        assertEquals(2, new DiceRoll(DiceKind.BOOST_ULTRA, 2, 2, 1).boosted(), "Boost 2 alone gives x1");
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.BOOST_ULTRA, 4, 4, 6), "Boost is 1-3");
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.BOOST_ULTRA, 4, 3, 7), "UltraBoost is 1-6");
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.BOOST_ULTRA, 4, 3, 0), "both dice are rolled");
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(DiceKind.BOOST, 4, 3, 2), "one extra die only");
        assertEquals(new DiceRoll(DiceKind.BOOST, 4, 3, 0), new DiceRoll(DiceKind.BOOST, 4, 3), "the old dice are unchanged");
    }

    @Test void eachDiceChoiceRollsTheRightDice() {
        java.util.function.IntFunction<Die> top = faces -> () -> faces;   // every extra die shows its highest face
        Die four = () -> 4;
        assertEquals(DiceRoll.standard(4), DiceStrategy.forKind(DiceKind.STANDARD, four, top).roll());
        assertEquals(new DiceRoll(DiceKind.BOOST, 4, 3), DiceStrategy.forKind(DiceKind.BOOST, four, top).roll());
        assertEquals(new DiceRoll(DiceKind.ULTRABOOST, 4, 6), DiceStrategy.forKind(DiceKind.ULTRABOOST, four, top).roll());
        DiceRoll both = DiceStrategy.forKind(DiceKind.BOOST_ULTRA, four, top).roll();
        assertEquals(new DiceRoll(DiceKind.BOOST_ULTRA, 4, 3, 6), both);
        assertEquals(DiceKind.BOOST_ULTRA, DiceStrategy.forKind(DiceKind.BOOST_ULTRA, four, top).kind());
    }

    @Test void aCustomGameMovesByBothDice() {
        GameSettings rules = GameSettings.custom(Difficulty.EASY, 0, 0, 0, 0, 0, DiceKind.BOOST_ULTRA);
        GameState state = GameFactory.create(PLAYERS, rules, new Random(3));
        java.util.function.IntFunction<Die> dice = faces -> () -> faces == 3 ? 2 : 3;   // Boost 2, UltraBoost 3: x (1 + 2) = x3
        int[] steps = {6, 2};
        int[] next = {0};
        Die step = () -> steps[Math.min(next[0]++, steps.length - 1)];
        TurnManager turns = new TurnManager(state, DiceStrategy.forKind(DiceKind.BOOST_ULTRA, step, dice), new MovementService(), new GameClock());
        turns.roll();                     // a 6: the piece leaves the castle (castle exit uses the step only)
        turns.selectPiece(0, 0);
        assertEquals(0, state.players().get(0).pieces().get(0).progress());
        turns.roll();                     // a 2 with x3: 6 squares on the shared route
        assertTrue(turns.snapshot().message().contains("2, Boost 2 and UltraBoost 3 (2 x (1 + 2) = 6)"), turns.snapshot().message());
        turns.selectPiece(0, 0);
        assertEquals(6, state.players().get(0).pieces().get(0).progress(), "2 x ((2 - 1) + (3 - 1)) = 6");
    }

    @Test void customRulesAreSavedAndLoaded() {
        GameSettings rules = GameSettings.custom(Difficulty.HARD, 3, 0, 2, 1, 50, DiceKind.BOOST_ULTRA);
        SavedGame game = new SavedGame(rules, 42L, "2026-12-27T15:00", 90,
            List.of(new SavedGame.SavedPlayer("Worod", PlayerColor.YELLOW, List.of(-1, -1, -1, -1)),
                    new SavedGame.SavedPlayer("Ayat", PlayerColor.BLUE, List.of(-1, -1, -1, -1))),
            List.of(), new SavedGame.Turn(0, 0, false, false, java.util.Set.of(), java.util.Set.of()));
        SavedGame back = SavedGameStore.read(SavedGameStore.write(game));
        assertEquals(rules, back.settings());
        assertEquals(Difficulty.HARD, back.level());
        assertEquals(game.rebuild().board().route(), back.rebuild().board().route(), "the same custom board comes back");
        SavedGame level = new SavedGame(Difficulty.MEDIUM, 42L, "2026-12-27T15:00", 90, game.players(), List.of(), game.turn());
        assertNull(SavedGameStore.write(level).getProperty("custom"), "a level's save is written as before");
        assertEquals(GameSettings.of(Difficulty.MEDIUM), SavedGameStore.read(SavedGameStore.write(level)).settings());
    }

    @Test void theRulesHaveAShortName() {
        GameSettings rules = GameSettings.custom(Difficulty.MEDIUM, 1, 0, 2, 1, 45, DiceKind.BOOST_ULTRA);
        assertEquals("Custom", rules.label());
        assertEquals("Medium", GameSettings.of(Difficulty.MEDIUM).label());
        assertEquals("Medium board  ·  3 questions  ·  1 surprise  ·  45 s timer  ·  Boost + UltraBoost dice", rules.summary());
        assertEquals("Easy board  ·  no questions  ·  no surprises  ·  no timer  ·  standard die",
            GameSettings.custom(Difficulty.EASY, 0, 0, 0, 0, 0, DiceKind.STANDARD).summary());
    }
}
