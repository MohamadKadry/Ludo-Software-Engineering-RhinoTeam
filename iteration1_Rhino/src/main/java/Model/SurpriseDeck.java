package Model;

import java.util.Objects;
import java.util.function.IntUnaryOperator;
import java.util.random.RandomGenerator;

/**
 * Draws a surprise with the V2 chances: a uniform number 0-99 is mapped onto the outcomes in order,
 * each taking as many numbers as its percent (10, 10, 10, 30, 30, 10).
 */
public final class SurpriseDeck {
    private final IntUnaryOperator below;   // below.applyAsInt(n) gives a uniform number in [0, n)

    public SurpriseDeck(RandomGenerator random) { this((IntUnaryOperator) Objects.requireNonNull(random)::nextInt); }
    /** For tests: {@code below} returns the "random" number in [0, n). */
    public SurpriseDeck(IntUnaryOperator below) {
        this.below = Objects.requireNonNull(below);
        int total = 0;
        for (SurpriseOutcome o : SurpriseOutcome.values()) total += o.percent();
        if (total != 100) throw new IllegalStateException("Surprise chances must add up to 100%, not " + total + "%.");
    }

    public SurpriseOutcome draw() { return outcomeFor(below.applyAsInt(100)); }

    /** The outcome for a number 0-99. */
    static SurpriseOutcome outcomeFor(int roll) {
        if (roll < 0 || roll > 99) throw new IllegalArgumentException("Expected 0-99, got " + roll + ".");
        int upTo = 0;
        for (SurpriseOutcome o : SurpriseOutcome.values()) {
            upTo += o.percent();
            if (roll < upTo) return o;
        }
        throw new AssertionError("unreachable");
    }
}
