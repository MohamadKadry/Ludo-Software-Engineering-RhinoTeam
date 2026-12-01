package Model;

/**
 * Board orientation follows the Easy diagram: green NW, yellow NE, blue SE, red SW.
 * {@code startIndex} is the route index of the colour's start square (#), one square in from the
 * edge as in the V2 picture; the colour's arrow is two squares behind it, so a lap is 51 squares.
 */
public enum PlayerColor {
    GREEN("Green", 0x21895E, 1), YELLOW("Yellow", 0xD9A31A, 14),
    BLUE("Blue", 0x3474CC, 27), RED("Red", 0xCE4E57, 40);

    private final String label;
    private final int rgb;
    private final int startIndex;
    PlayerColor(String label, int rgb, int startIndex) {
        this.label = label; this.rgb = rgb; this.startIndex = startIndex;
    }
    public String label() { return label; }
    public int rgb() { return rgb; }
    public int startIndex() { return startIndex; }
    public int arrowIndex() { return (startIndex + 50) % 52; }
    @Override public String toString() { return label; }
}
