package Model;

import java.util.Objects;
import java.util.function.LongSupplier;

public final class GameClock {
    private final LongSupplier nanos;
    private final long started;
    /** Time spent paused so far, and when the current pause began (-1: not paused). */
    private long pausedTotal, pausedAt = -1;
    public GameClock() { this(System::nanoTime); }
    public GameClock(LongSupplier nanos) { this(nanos, 0); }
    /** A clock that already shows {@code alreadyElapsed} seconds (a saved game played on). */
    public GameClock(LongSupplier nanos, long alreadyElapsed) {
        this.nanos = Objects.requireNonNull(nanos);
        if (alreadyElapsed < 0) throw new IllegalArgumentException("Time cannot be negative.");
        this.started = nanos.getAsLong() - alreadyElapsed * 1_000_000_000L;
    }
    /** For a saved game: starts at the time it had when it was saved. */
    public static GameClock resumedAt(long alreadyElapsed) { return new GameClock(System::nanoTime, alreadyElapsed); }
    /** Seconds played; time spent paused does not count. */
    public synchronized long elapsedSeconds() {
        long now = pausedAt >= 0 ? pausedAt : nanos.getAsLong();
        return Math.max(0, (now - started - pausedTotal) / 1_000_000_000L);
    }
    /** Stops the clock (Pause button). Pausing twice is the same as once. */
    public synchronized void pause() { if (pausedAt < 0) pausedAt = nanos.getAsLong(); }
    /** Starts the clock again from where it stopped. */
    public synchronized void resume() {
        if (pausedAt < 0) return;
        pausedTotal += nanos.getAsLong() - pausedAt;
        pausedAt = -1;
    }
    public synchronized boolean isPaused() { return pausedAt >= 0; }
    public static String format(long seconds) {
        if (seconds < 0) throw new IllegalArgumentException("Time cannot be negative.");
        return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }
}
