package Model;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** A logged-in admin. Ends on logout or after {@link #IDLE_LIMIT} without activity. */
public final class AdminSession {
    public static final Duration IDLE_LIMIT = Duration.ofMinutes(5);
    private final Clock clock;
    private Instant lastActivity;
    private boolean ended;

    AdminSession(Clock clock) { this.clock = clock; this.lastActivity = clock.instant(); }

    public synchronized boolean isActive() {
        return !ended && Duration.between(lastActivity, clock.instant()).compareTo(IDLE_LIMIT) < 0;
    }
    /** Records activity, so the session stays open. Does nothing once it has ended. */
    public synchronized void touch() { if (isActive()) lastActivity = clock.instant(); }
    public synchronized void logout() { ended = true; }
}
