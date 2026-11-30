package Model;

import java.util.Objects;

/** Medium: the step die plus a Boost die (1-3, equal chances). The move is (N - 1) x step. */
public final class BoostDiceStrategy implements DiceStrategy {
    private final Die step, boost;
    public BoostDiceStrategy(Die step, Die boost) {
        this.step = Objects.requireNonNull(step, "step"); this.boost = Objects.requireNonNull(boost, "boost");
    }
    @Override public DiceKind kind() { return DiceKind.BOOST; }
    @Override public DiceRoll roll() { return new DiceRoll(DiceKind.BOOST, step.roll(), boost.roll()); }
}
