package Model;

import java.util.Objects;

/** Hard: the step die plus an UltraBoost die (1-6, equal chances). The move is (N - 1) x step. */
public final class UltraBoostDiceStrategy implements DiceStrategy {
    private final Die step, ultra;
    public UltraBoostDiceStrategy(Die step, Die ultra) {
        this.step = Objects.requireNonNull(step, "step"); this.ultra = Objects.requireNonNull(ultra, "ultra");
    }
    @Override public DiceKind kind() { return DiceKind.ULTRABOOST; }
    @Override public DiceRoll roll() { return new DiceRoll(DiceKind.ULTRABOOST, step.roll(), ultra.roll()); }
}
