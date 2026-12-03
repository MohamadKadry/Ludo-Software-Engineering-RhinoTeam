package Model;

import java.util.Objects;

/**
 * One turn's dice. {@code step} is the standard 1-6 die. With a Boost or UltraBoost die showing N,
 * the multiplied move is (N - 1) x step (Ludo V2, "Game dice"). Without a boost die the multiplier is 1.
 */
public record DiceRoll(DiceKind kind, int step, int boostFace) {
    public DiceRoll {
        Objects.requireNonNull(kind, "kind");
        if (step < 1 || step > 6) throw new IllegalArgumentException("The step die must be 1-6.");
        if (kind.hasBoost() ? boostFace < 1 || boostFace > kind.boostFaces() : boostFace != 0)
            throw new IllegalArgumentException(kind.hasBoost()
                ? "The " + kind + " die must be 1-" + kind.boostFaces() + "." : "The standard dice have no boost die.");
    }
    public static DiceRoll standard(int step) { return new DiceRoll(DiceKind.STANDARD, step, 0); }
    /** N - 1 for a boost die showing N; 1 for the standard dice. */
    public int multiplier() { return kind.hasBoost() ? boostFace - 1 : 1; }
    /** Steps for a piece on the shared route: the multiplied result. */
    public int boosted() { return step * multiplier(); }
}
