package Model;

import java.util.Objects;
import java.util.function.LongSupplier;

public final class GameClock {
    private final LongSupplier nanos;
    private final long started;
    public GameClock() { this(System::nanoTime); }
    public GameClock(LongSupplier nanos) { this.nanos = Objects.requireNonNull(nanos); this.started = nanos.getAsLong(); }
    public long elapsedSeconds() { return Math.max(0, (nanos.getAsLong() - started) / 1_000_000_000L); }
    public static String format(long seconds) {
        if (seconds < 0) throw new IllegalArgumentException("Time cannot be negative.");
        return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }
}
