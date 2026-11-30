package Model;

/** The dice used at each difficulty: Easy rolls the step die only; Medium adds Boost; Hard adds UltraBoost. */
public enum DiceKind {
    STANDARD("Standard", 0), BOOST("Boost", 3), ULTRABOOST("UltraBoost", 6);
    private final String label;
    private final int faces;
    DiceKind(String label, int faces) { this.label = label; this.faces = faces; }
    /** Faces of the extra (multiplier) die; 0 when there is none. */
    public int boostFaces() { return faces; }
    public boolean hasBoost() { return faces > 0; }
    @Override public String toString() { return label; }
}
