package Model;

import java.util.List;

public final class Player {
    private final int id;
    private final String name;
    private final PlayerColor color;
    private final boolean computer;
    private boolean shieldAvailable = true;
    private final List<Piece> pieces = List.of(new Piece(0), new Piece(1), new Piece(2), new Piece(3));
    Player(int id, String name, PlayerColor color) { this(id, name, color, false); }
    Player(int id, String name, PlayerColor color, boolean computer) {
        this.id = id; this.name = name; this.color = color; this.computer = computer;
    }
    public boolean computer() { return computer; }
    public boolean shieldAvailable() { return shieldAvailable; }
    void useShield() {
        if (!shieldAvailable) throw new IllegalStateException("Shield already used.");
        shieldAvailable = false;
    }
    void restoreShield(boolean available) { shieldAvailable = available; }
    public int id() { return id; }
    public String name() { return name; }
    public PlayerColor color() { return color; }
    public List<Piece> pieces() { return pieces; }
}
