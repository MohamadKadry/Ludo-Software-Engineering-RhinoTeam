package Model;

/** Board orientation follows the Easy diagram: green NW, yellow NE, blue SE, red SW. */
public enum PlayerColor {
    GREEN("Green", 0x21895E, 0), YELLOW("Yellow", 0xD9A31A, 13),
    BLUE("Blue", 0x3474CC, 26), RED("Red", 0xCE4E57, 39);

    private final String label;
    private final int rgb;
    private final int startIndex;
    PlayerColor(String label, int rgb, int startIndex) {
        this.label = label; this.rgb = rgb; this.startIndex = startIndex;
    }
    public String label() { return label; }
    public int rgb() { return rgb; }
    public int startIndex() { return startIndex; }
    public int arrowIndex() { return (startIndex + 51) % 52; }
    @Override public String toString() { return label; }
}
