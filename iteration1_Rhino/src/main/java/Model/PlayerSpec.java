package Model;

public record PlayerSpec(String name, PlayerColor color, boolean computer) {
    public PlayerSpec(String name, PlayerColor color) { this(name, color, false); }
}
