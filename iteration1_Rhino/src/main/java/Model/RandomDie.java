package Model;

import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;

/** A fair die: every face from 1 to {@code faces} has the same chance. */
public final class RandomDie implements Die {
    private final RandomGenerator random;
    private final int faces;
    public RandomDie() { this(6, new Random()); }
    public RandomDie(RandomGenerator random) { this(6, random); }
    public RandomDie(int faces) { this(faces, new Random()); }
    public RandomDie(int faces, RandomGenerator random) {
        if (faces < 1) throw new IllegalArgumentException("A die needs at least one face.");
        this.faces = faces; this.random = Objects.requireNonNull(random);
    }
    public int faces() { return faces; }
    @Override public int roll() { return random.nextInt(faces) + 1; }
}
