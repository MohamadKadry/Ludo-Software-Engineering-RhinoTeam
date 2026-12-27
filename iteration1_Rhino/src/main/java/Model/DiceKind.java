package Model;

/**
 * The dice used at each difficulty: Easy rolls the step die only; Medium adds Boost; Hard adds UltraBoost.
 * A custom game can also roll both extra dice together ({@link #BOOST_ULTRA}): Boost (1-3) and UltraBoost (1-6).
 */
public enum DiceKind {
    STANDARD("Standard", 0), BOOST("Boost", 3), ULTRABOOST("UltraBoost", 6), BOOST_ULTRA("Boost + UltraBoost", 3);
    private final String label;
    private final int faces;
    DiceKind(String label, int faces) { this.label = label; this.faces = faces; }
    /** Faces of the extra (multiplier) die; 0 when there is none. */
    public int boostFaces() { return faces; }
    public boolean hasBoost() { return faces > 0; }
    /** True when an UltraBoost die (1-6) is rolled next to the Boost die (custom games only). */
    public boolean hasSecondBoost() { return this == BOOST_ULTRA; }
    @Override public String toString() { return label; }
}
