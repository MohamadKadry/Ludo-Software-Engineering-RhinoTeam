package Model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * One finished game as kept in the history file: its number, level, start time, the players'
 * names in finishing order (two to four) and how long it lasted.
 */
public record GameRecord(int gameId, Difficulty difficulty, LocalDateTime startedAt, List<String> placings, long durationSeconds) {
    public GameRecord {
        if (gameId < 1) throw new IllegalArgumentException("A game number starts at 1.");
        Objects.requireNonNull(difficulty, "difficulty");
        Objects.requireNonNull(startedAt, "startedAt");
        placings = List.copyOf(Objects.requireNonNull(placings, "placings"));
        if (placings.size() < 2 || placings.size() > 4) throw new IllegalArgumentException("A game has two to four players.");
        if (durationSeconds < 0) throw new IllegalArgumentException("A game cannot last a negative time.");
    }

    /** The name in the given place (1 to 4), or an empty string when fewer players took part. */
    public String place(int place) { return place >= 1 && place <= placings.size() ? placings.get(place - 1) : ""; }

    /** The same game with another number; used when the store gives the next free number. */
    public GameRecord withId(int id) { return new GameRecord(id, difficulty, startedAt, placings, durationSeconds); }

    /** A finished game from its final snapshot: names in ranking order. The number is set when it is saved. */
    public static GameRecord of(GameSnapshot finished, Difficulty difficulty, LocalDateTime startedAt) {
        if (!finished.finished()) throw new IllegalArgumentException("Only a finished game can be recorded.");
        List<String> names = finished.ranking().stream()
            .map(id -> finished.players().stream().filter(p -> p.id() == id).findFirst().orElseThrow().name())
            .toList();
        return new GameRecord(1, difficulty, startedAt, names, finished.elapsedSeconds());
    }
}
