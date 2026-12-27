package Model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Feature: Pause stops the game clock; the paused time is not counted in the match duration. */
class GameClockPauseTest {
    private long now = 0;
    private static final long SECOND = 1_000_000_000L;

    @Test void pausedTimeIsNotCounted() {
        GameClock clock = new GameClock(() -> now);
        now = 10 * SECOND;
        assertEquals(10, clock.elapsedSeconds());
        clock.pause();
        assertTrue(clock.isPaused());
        now = 70 * SECOND;
        assertEquals(10, clock.elapsedSeconds(), "the clock stands still while paused");
        clock.resume();
        assertFalse(clock.isPaused());
        now = 75 * SECOND;
        assertEquals(15, clock.elapsedSeconds(), "and goes on from where it stopped");
    }

    @Test void pausingOrResumingTwiceChangesNothing() {
        GameClock clock = new GameClock(() -> now);
        now = 5 * SECOND; clock.pause();
        now = 8 * SECOND; clock.pause();          // second pause: still counts from 5
        now = 20 * SECOND; clock.resume(); clock.resume();
        now = 22 * SECOND;
        assertEquals(7, clock.elapsedSeconds());
    }
}
