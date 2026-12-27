package Model;

import java.util.Objects;

/**
 * Custom games: the step die plus both extra dice, Boost (1-3) and UltraBoost (1-6).
 * The two multipliers are added: the move is step x ((Boost - 1) + (UltraBoost - 1)), from 0 to 42 squares.
 */
public final class BoostUltraDiceStrategy implements DiceStrategy {
    private final Die step, boost, ultra;
    public BoostUltraDiceStrategy(Die step, Die boost, Die ultra) {
        this.step = Objects.requireNonNull(step, "step");
        this.boost = Objects.requireNonNull(boost, "boost"); this.ultra = Objects.requireNonNull(ultra, "ultra");
    }
    @Override public DiceKind kind() { return DiceKind.BOOST_ULTRA; }
    @Override public DiceRoll roll() { return new DiceRoll(DiceKind.BOOST_ULTRA, step.roll(), boost.roll(), ultra.roll()); }
}
