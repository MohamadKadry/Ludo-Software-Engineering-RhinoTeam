package Model;

import java.util.Objects;

/** Easy: the standard 1-6 step die alone. */
public final class StandardDiceStrategy implements DiceStrategy {
    private final Die step;
    public StandardDiceStrategy(Die step) { this.step = Objects.requireNonNull(step, "step"); }
    @Override public DiceKind kind() { return DiceKind.STANDARD; }
    @Override public DiceRoll roll() { return DiceRoll.standard(step.roll()); }
}
