package Model;

import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;

public final class RandomDie implements Die {
    private final RandomGenerator random;
    public RandomDie() { this(new Random()); }
    public RandomDie(RandomGenerator random) { this.random = Objects.requireNonNull(random); }
    @Override public int roll() { return random.nextInt(6) + 1; }
}
