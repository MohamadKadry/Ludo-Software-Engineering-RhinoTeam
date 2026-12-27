package Model;

import java.util.Objects;
import java.util.function.IntFunction;

/**
 * Strategy pattern: how a turn's dice are rolled. TurnManager (the context) only calls {@link #roll()},
 * so a difficulty's dice can change without touching the turn or movement rules.
 */
public interface DiceStrategy {
    DiceKind kind();
    DiceRoll roll();

    /**
     * Picks the strategy for a difficulty. {@code boostDie} makes a fair die with the given number of faces.
     * Easy: step die only. Medium: step + Boost (1-3). Hard: step + UltraBoost (1-6).
     */
    static DiceStrategy forDifficulty(Difficulty difficulty, Die stepDie, IntFunction<Die> boostDie) {
        Objects.requireNonNull(difficulty, "difficulty"); Objects.requireNonNull(boostDie, "boostDie");
        return switch (difficulty) {
            case EASY -> new StandardDiceStrategy(stepDie);
            case MEDIUM -> new BoostDiceStrategy(stepDie, boostDie.apply(DiceKind.BOOST.boostFaces()));
            case HARD -> new UltraBoostDiceStrategy(stepDie, boostDie.apply(DiceKind.ULTRABOOST.boostFaces()));
        };
    }

    /** Picks the strategy for a chosen set of dice (custom games): the step die, plus Boost, UltraBoost or both. */
    static DiceStrategy forKind(DiceKind kind, Die stepDie, IntFunction<Die> boostDie) {
        Objects.requireNonNull(kind, "kind"); Objects.requireNonNull(boostDie, "boostDie");
        return switch (kind) {
            case STANDARD -> new StandardDiceStrategy(stepDie);
            case BOOST -> new BoostDiceStrategy(stepDie, boostDie.apply(DiceKind.BOOST.boostFaces()));
            case ULTRABOOST -> new UltraBoostDiceStrategy(stepDie, boostDie.apply(DiceKind.ULTRABOOST.boostFaces()));
            case BOOST_ULTRA -> new BoostUltraDiceStrategy(stepDie, boostDie.apply(DiceKind.BOOST.boostFaces()),
                boostDie.apply(DiceKind.ULTRABOOST.boostFaces()));
        };
    }
}
