package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: a game in progress is saved to a file and can be continued exactly where it was. */
class SavedGameTest {
    static SavedGame sample() {
        return new SavedGame(Difficulty.MEDIUM, 1234L, "2026-12-26T21:00", 754,
            List.of(new SavedGame.SavedPlayer("Worod", PlayerColor.YELLOW, List.of(-1, 0, 5, 17)),
                    new SavedGame.SavedPlayer("שאדי", PlayerColor.BLUE, List.of(-1, -1, -1, 2))),
            List.of(), new SavedGame.Turn(1, 1, false, false, Set.of(0), Set.of()));
    }

    @Test void untimedPresetsSurviveContinueAndOldSavesKeepTheirDefaults() {
        SavedGame g = sample();
        for (Difficulty level : List.of(Difficulty.MEDIUM, Difficulty.HARD)) {
            var settings = GameSettings.preset(level, false);
            assertFalse(settings.custom());
            assertEquals(0, settings.questionSeconds());
            assertEquals(GameSettings.of(level).dice(), settings.dice());
            var saved = new SavedGame(settings, g.boardSeed(), g.startedAt(), g.elapsed(),
                    g.players(), g.ranking(), g.turn());
            var data = SavedGameStore.write(saved);
            assertEquals(saved, SavedGameStore.read(data));
            data.remove("timerOff");
            assertEquals(GameSettings.of(level), SavedGameStore.read(data).settings());
        }
    }

    @Test void theSameSeedBuildsTheSameBoard() {
        GameState a = sample().rebuild(), b = sample().rebuild();
        assertEquals(a.board().route().stream().map(Square::type).toList(), b.board().route().stream().map(Square::type).toList(),
            "question and surprise squares come back in the same places");
        assertEquals(116, a.board().routeLength(), "Medium board");
    }

    @Test void rebuildPutsThePiecesAndTheTurnBack() {
        GameState state = sample().rebuild();
        assertEquals(List.of(-1, 0, 5, 17), state.players().get(0).pieces().stream().map(Piece::progress).toList());
        assertEquals(2, state.players().get(1).pieces().get(3).progress());
        assertEquals(1, state.currentPlayerIndex(), "it is the second player's turn");
        assertEquals("שאדי", state.players().get(1).name(), "Hebrew names survive");
    }

    @Test void aFileRoundTripKeepsEverything(@TempDir Path dir) {
        SavedGameStore store = SavedGameStore.at(dir.resolve("saved-game.properties"));
        assertFalse(store.exists());
        store.save(sample());
        assertTrue(store.exists());
        assertEquals(sample(), store.load().orElseThrow());
        store.delete();
        assertFalse(store.exists(), "a finished game removes the save");
    }

    @Test void aDamagedFileCountsAsNoSavedGame(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("saved-game.properties");
        SavedGameStore store = SavedGameStore.at(file);
        store.save(sample());
        Files.writeString(file, Files.readString(file).replace("player.0.pieces=-1,0,5,17", "player.0.pieces=-1,0,5,9999"));
        assertTrue(store.load().isEmpty(), "a piece outside the board is rejected");
        Files.writeString(file, "nonsense");
        assertTrue(store.load().isEmpty());
    }

    @Test void theClockGoesOnFromTheSavedTime() {
        long[] now = {0};
        GameClock clock = new GameClock(() -> now[0], 754);
        assertEquals(754, clock.elapsedSeconds());
        now[0] = 6_000_000_000L;
        assertEquals(760, clock.elapsedSeconds());
    }

    @Test void aGameCanBeSavedOnlyBeforeARoll() {
        GameState state = GameFactory.create(List.of(new PlayerSpec("A", PlayerColor.GREEN), new PlayerSpec("B", PlayerColor.BLUE)),
            Difficulty.EASY, new java.util.Random(1));
        TurnManager turns = new TurnManager(state, () -> 6, new MovementService(), new GameClock());
        assertTrue(turns.canSave());
        turns.roll();   // a six: now a piece must be chosen
        assertFalse(turns.canSave());
        assertThrows(IllegalStateException.class, turns::saveTurn);
        turns.selectPiece(0, 0);
        assertTrue(turns.canSave(), "after the move a roll is next again");
        SavedGame.Turn t = turns.saveTurn();
        assertEquals(0, t.currentPlayer(), "a 6 gives the same player another roll");
        assertEquals(1, t.sixes());
    }
}
