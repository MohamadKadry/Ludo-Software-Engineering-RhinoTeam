package Model;

public record PlayerSpec(String name, PlayerColor color, boolean computer, boolean shield) {
    public PlayerSpec(String name, PlayerColor color, boolean computer) { this(name, color, computer, false); }
    public PlayerSpec(String name, PlayerColor color) { this(name, color, false); }
}
