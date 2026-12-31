package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ComputerAndShieldTest {
    private static final List<PlayerSpec> HUMAN = List.of(
        new PlayerSpec("Human", PlayerColor.GREEN, false, true), new PlayerSpec("Friend", PlayerColor.YELLOW, false, true));
    private static final List<PlayerSpec> CPU = List.of(
        new PlayerSpec("Human", PlayerColor.GREEN), new PlayerSpec("Computer 1", PlayerColor.YELLOW, true));

    private static GameState game(Difficulty level) { return GameFactory.create(HUMAN, level, new Random(99)); }

    /** Put two pieces one step apart, with the landing able to capture. */
    private static int[] capturePosition(GameState state, boolean backward) {
        Board board = state.board();
        Player a = state.players().get(0), b = state.players().get(1);
        for (int to = 2; to < board.sharedLength(a.color()) - 2; to++) {
            Square square = board.pieceSquare(a.color(), to);
            if (square.type().protectsFromCapture()) continue;
            for (int target = 1; target < board.sharedLength(b.color()); target++) {
                if (!board.pieceSquare(b.color(), target).cell().equals(square.cell())) continue;
                a.pieces().get(0).setProgress(to + (backward ? 1 : -1));
                b.pieces().get(0).setProgress(target);
                return new int[]{a.pieces().get(0).progress(), target, to};
            }
        }
        throw new AssertionError("Cannot place a capture");
    }

    @Test void defenderCanCancelOnlyTheCaptureAcrossAllLevels() {
        for (Difficulty level : Difficulty.values()) {
            var state = game(level);
            int[] pos = capturePosition(state, false);
            int[] calls = {0};
            var movement = new MovementService(attempt -> {
                calls[0]++;
                assertEquals(0, attempt.attackerId());
                assertEquals(1, attempt.defenderId());
                assertEquals(0, attempt.pieceId());
                assertEquals(pos[2], state.players().get(0).pieces().get(0).progress(),
                    "the attacker landed before the defender was asked");
                assertEquals(pos[1], state.players().get(1).pieces().get(0).progress());
                assertTrue(state.players().get(1).shieldAvailable(), "not spent until the decision");
                return true;
            });
            assertTrue(movement.move(state, 0, 0, 1).accepted());
            assertEquals(pos[2], state.players().get(0).pieces().get(0).progress());
            assertEquals(pos[1], state.players().get(1).pieces().get(0).progress());
            assertEquals(state.board().pieceSquare(PlayerColor.GREEN, pos[2]).cell(),
                         state.board().pieceSquare(PlayerColor.YELLOW, pos[1]).cell());
            assertTrue(state.players().get(0).shieldAvailable());
            assertFalse(state.players().get(1).shieldAvailable());
            // Set up a later attack on the same defender: the spent shield cannot be reused.
            state.players().get(0).pieces().get(0).setProgress(pos[0]);
            assertTrue(movement.move(state, 0, 0, 1).accepted());
            assertEquals(-1, state.players().get(1).pieces().get(0).progress());
            assertEquals(1, calls[0], "the shield cannot be reused");
        }
    }

    @Test void decliningKeepsTheShieldAndAllowsNormalCapture() {
        var state = game(Difficulty.EASY);
        int[] pos = capturePosition(state, false);
        var movement = new MovementService(attempt -> {
            assertEquals(pos[2], state.currentPlayer().pieces().get(0).progress());
            assertEquals(pos[1], state.players().get(1).pieces().get(0).progress());
            return false;
        });
        movement.move(state, 0, 0, 1);
        assertEquals(pos[2], state.currentPlayer().pieces().get(0).progress());
        assertTrue(state.players().get(1).shieldAvailable());
        assertEquals(-1, state.players().get(1).pieces().get(0).progress());
    }

    @Test void safeSquareDoesNotAskOrConsumeShield() {
        var state = game(Difficulty.EASY);
        state.players().get(0).pieces().get(0).setProgress(12);
        state.players().get(1).pieces().get(0).setProgress(0);
        var movement = new MovementService(attempt -> { fail("A protected square cannot be captured"); return true; });
        movement.move(state, 0, 0, 1);
        assertEquals(13, state.players().get(0).pieces().get(0).progress());
        assertTrue(state.players().get(1).shieldAvailable());
    }

    @Test void protectsAgainstQuestionAndSurpriseLandings() {
        var forward = game(Difficulty.HARD);
        int[] f = capturePosition(forward, false);
        var movement = new MovementService(attempt -> true);
        assertEquals(1, movement.moveForward(forward, 0, 0, 1));
        assertEquals(f[2], forward.players().get(0).pieces().get(0).progress());
        assertEquals(f[1], forward.players().get(1).pieces().get(0).progress());
        assertFalse(forward.players().get(1).shieldAvailable());
        var backward = game(Difficulty.MEDIUM);
        int[] b = capturePosition(backward, true);
        assertEquals(1, movement.moveBack(backward, 0, 0, 1));
        assertEquals(b[2], backward.players().get(0).pieces().get(0).progress());
        assertEquals(b[1], backward.players().get(1).pieces().get(0).progress());
        assertFalse(backward.players().get(1).shieldAvailable());
    }

    @Test void shieldKeepsBothOnLandingSquareAndTurnContinues() {
        var state = game(Difficulty.EASY);
        int[] pos = capturePosition(state, false);
        TurnManager[] active = new TurnManager[1];
        var manager = new TurnManager(state, () -> 1, new MovementService(attempt -> {
            var waiting = active[0].snapshot();
            assertEquals(TurnPhase.AWAITING_SHIELD, waiting.phase());
            assertEquals(pos[2], waiting.players().get(0).pieces().get(0).progress());
            assertEquals(pos[1], waiting.players().get(1).pieces().get(0).progress());
            assertTrue(waiting.availablePieces().isEmpty());
            assertFalse(active[0].canSave());
            assertFalse(active[0].roll().accepted());
            assertFalse(active[0].selectPiece(0, 0).accepted());
            return true;
        }), new GameClock());
        active[0] = manager;
        assertTrue(manager.roll().accepted());
        assertTrue(manager.selectPiece(0, 0).accepted());
        var snapshot = manager.snapshot();
        assertEquals(1, snapshot.currentPlayer());
        assertEquals(TurnPhase.READY_TO_ROLL, snapshot.phase());
        assertEquals(pos[2], snapshot.players().get(0).pieces().get(0).progress());
        assertEquals(pos[1], snapshot.players().get(1).pieces().get(0).progress());
        assertFalse(snapshot.players().get(1).shieldAvailable());
        assertTrue(snapshot.message().contains("used their shield"));

        // The defender may walk away from the shared square normally.
        assertTrue(manager.roll().accepted());
        assertTrue(manager.selectPiece(1, 0).accepted());
        assertEquals(pos[1] + 1, manager.snapshot().players().get(1).pieces().get(0).progress());
        assertEquals(pos[2], manager.snapshot().players().get(0).pieces().get(0).progress());
    }

    @Test void shieldOnASixStillGrantsTheOrdinaryExtraRoll() {
        var state = game(Difficulty.EASY);
        Player attacker = state.currentPlayer();
        // Find a valid destination at least six squares from the start.
        Board board = state.board();
        for (int to = 6; to < board.sharedLength(attacker.color()); to++) {
            Square square = board.pieceSquare(attacker.color(), to);
            if (square.type().protectsFromCapture()) continue;
            for (int target = 1; target < board.sharedLength(PlayerColor.YELLOW); target++) {
                if (!board.pieceSquare(PlayerColor.YELLOW, target).cell().equals(square.cell())) continue;
                attacker.pieces().get(0).setProgress(to - 6);
                state.players().get(1).pieces().get(0).setProgress(target);
                var manager = new TurnManager(state, () -> 6, new MovementService(attempt -> true), new GameClock());
                assertTrue(manager.roll().accepted());
                assertTrue(manager.selectPiece(0, 0).accepted());
                assertEquals(0, manager.snapshot().currentPlayer());
                assertEquals(TurnPhase.READY_TO_ROLL, manager.snapshot().phase());
                assertEquals(to, attacker.pieces().get(0).progress());
                assertEquals(target, state.players().get(1).pieces().get(0).progress());
                return;
            }
        }
        fail("No suitable six-step capture");
    }

    @Test void questionRulesRemainNormalWhenShieldIsUsedOnAQuestionSquare() {
        var state = game(Difficulty.MEDIUM);
        var board = state.board();
        var a = state.players().get(0);
        var b = state.players().get(1);
        for (int to = 1; to < board.sharedLength(a.color()); to++) {
            var square = board.pieceSquare(a.color(), to);
            if (square.type() != SquareType.QUESTION) continue;
            for (int target = 1; target < board.sharedLength(b.color()); target++) {
                if (!board.pieceSquare(b.color(), target).cell().equals(square.cell())) continue;
                a.pieces().get(0).setProgress(to - 1);
                b.pieces().get(0).setProgress(target);
                var service = new QuestionService(new QuestionBank(QuestionCatalog.builtIn()), new Random(1));
                var manager = new TurnManager(state, new StandardDiceStrategy(() -> 1),
                    new UltraBoostDiceStrategy(() -> 1, () -> 1), () -> 1, new SurpriseDeck(new Random(1)),
                    service, new MovementService(attempt -> true), new GameClock());
                assertTrue(manager.roll().accepted());
                assertTrue(manager.selectPiece(0, 0).accepted());
                assertEquals(TurnPhase.AWAITING_ANSWER, manager.snapshot().phase());
                assertEquals(to, a.pieces().get(0).progress());
                assertEquals(target, b.pieces().get(0).progress());
                assertEquals(square.questionDifficulty(), manager.snapshot().question().difficulty());
                assertFalse(b.shieldAvailable());
                return;
            }
        }
        fail("No shared question square");
    }

    @Test void computersAreOnlyAvailableOnPresetEasy() {
        assertTrue(GameFactory.create(CPU, Difficulty.EASY, new Random(1)).players().get(1).computer());
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(CPU, Difficulty.MEDIUM, new Random(1)));
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(CPU, Difficulty.HARD, new Random(1)));
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(CPU,
            GameSettings.custom(Difficulty.EASY, 1, 0, 0, 0, 0, DiceKind.STANDARD), new Random(1)));
        assertThrows(IllegalArgumentException.class, () -> GameFactory.create(List.of(CPU.get(1), CPU.get(0)),
            Difficulty.EASY, new Random(1)));
    }

    @Test void computerCannotTakeHumanTurnAndSelectsLegalPiece() {
        var state = GameFactory.create(CPU, Difficulty.EASY, new Random(1));
        var manager = new TurnManager(state, () -> 6, new MovementService(), new GameClock());
        assertFalse(manager.playComputerStep().accepted());
        state.restore(List.of(), 1);
        assertTrue(manager.playComputerStep().accepted());
        assertEquals(TurnPhase.AWAITING_SELECTION, manager.snapshot().phase());
        assertTrue(manager.playComputerStep().accepted());
        assertTrue(state.players().get(1).pieces().stream().anyMatch(p -> p.progress() == 0));
        assertTrue(manager.computerTurn(), "six grants another roll");
    }

    @Test void easyComputerMatchesCompleteUsingOnlyLegalMoves() {
        for (int n = 2; n <= 4; n++) {
            List<PlayerSpec> specs = new ArrayList<>();
            for (int seat = 0; seat < n; seat++)
                specs.add(new PlayerSpec("Player " + seat, PlayerColor.values()[seat], seat > 0, true));
            for (int seed = 0; seed < 5; seed++) {
                Random random = new Random(seed);
                var state = GameFactory.create(specs, Difficulty.EASY, random);
                var manager = new TurnManager(state, () -> random.nextInt(6) + 1,
                    new MovementService(attempt -> true), new GameClock());
                for (int step = 0; step < 20000 && !manager.snapshot().finished(); step++) {
                    var snap = manager.snapshot();
                    MoveResult move = manager.computerTurn() ? manager.playComputerStep()
                        : snap.phase() == TurnPhase.READY_TO_ROLL ? manager.roll()
                        : manager.selectPiece(snap.currentPlayer(), snap.availablePieces().get(0));
                    assertTrue(move.accepted(), move.message());
                }
                assertTrue(manager.snapshot().finished(), "all players get ranks");
            }
        }
    }

    @Test void savedGameRetainsComputerSeatsAndSpentShield(@TempDir Path dir) {
        var saved = new SavedGame(Difficulty.EASY, 22L, "2026-12-26T21:00", 10,
            List.of(new SavedGame.SavedPlayer("Human", PlayerColor.GREEN, List.of(-1, 0, 5, 10), false, false),
                    new SavedGame.SavedPlayer("Computer 1", PlayerColor.YELLOW, List.of(-1, -1, -1, 1), true, true)),
            List.of(), new SavedGame.Turn(1, 0, false, false, Set.of(), Set.of()));
        var store = SavedGameStore.at(dir.resolve("saved-game.properties"));
        store.save(saved);
        var reopened = SavedGameStore.at(dir.resolve("saved-game.properties")).load().orElseThrow();
        assertEquals(saved, reopened);
        var state = reopened.rebuild();
        assertFalse(state.players().get(0).shieldAvailable());
        assertTrue(state.players().get(1).computer());
        assertTrue(state.players().get(1).shieldAvailable());
        assertEquals(1, state.currentPlayerIndex());
    }

    @Test void oldSaveDefaultsToLocalPlayersAndAvailableShields() {
        var properties = SavedGameStore.write(SavedGameTest.sample());
        properties.remove("player.0.computer");
        properties.remove("player.1.computer");
        properties.remove("player.0.shield");
        properties.remove("player.1.shield");
        var state = SavedGameStore.read(properties).rebuild();
        assertTrue(state.players().stream().noneMatch(Player::computer));
        assertTrue(state.players().stream().allMatch(Player::shieldAvailable));
    }
}
