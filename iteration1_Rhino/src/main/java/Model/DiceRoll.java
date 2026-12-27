package Model;

import java.util.Objects;

/**
 * One turn's dice. {@code step} is the standard 1-6 die. With a Boost or UltraBoost die showing N,
 * the multiplied move is (N - 1) x step (Ludo V2, "Game dice"). Without a boost die the multiplier is 1.
 * With both extra dice (custom games) the two multipliers are added: step x ((Boost - 1) + (UltraBoost - 1)),
 * so {@code boostFace} is the Boost die (1-3) and {@code ultraFace} the UltraBoost die (1-6).
 */
public record DiceRoll(DiceKind kind, int step, int boostFace, int ultraFace) {
    public DiceRoll(DiceKind kind, int step, int boostFace) { this(kind, step, boostFace, 0); }
    public DiceRoll {
        Objects.requireNonNull(kind, "kind");
        if (step < 1 || step > 6) throw new IllegalArgumentException("The step die must be 1-6.");
        if (kind.hasBoost() ? boostFace < 1 || boostFace > kind.boostFaces() : boostFace != 0)
            throw new IllegalArgumentException(kind.hasBoost()
                ? "The " + kind + " die must be 1-" + kind.boostFaces() + "." : "The standard dice have no boost die.");
        if (kind.hasSecondBoost() ? ultraFace < 1 || ultraFace > 6 : ultraFace != 0)
            throw new IllegalArgumentException(kind.hasSecondBoost() ? "The UltraBoost die must be 1-6." : "Only Boost + UltraBoost has a second extra die.");
    }
    public static DiceRoll standard(int step) { return new DiceRoll(DiceKind.STANDARD, step, 0); }
    /** N - 1 for a boost die showing N; (Boost - 1) + (UltraBoost - 1) with both; 1 for the standard dice. */
    public int multiplier() {
        if (kind.hasSecondBoost()) return (boostFace - 1) + (ultraFace - 1);
        return kind.hasBoost() ? boostFace - 1 : 1;
    }
    /** Steps for a piece on the shared route: the multiplied result. */
    public int boosted() { return step * multiplier(); }
}
