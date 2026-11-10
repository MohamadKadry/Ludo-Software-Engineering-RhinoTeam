package Model;

import java.util.List;

public final class Player {
    private final int id;
    private final String name;
    private final PlayerColor color;
    private final List<Piece> pieces = List.of(new Piece(0), new Piece(1), new Piece(2), new Piece(3));
    Player(int id, String name, PlayerColor color) { this.id = id; this.name = name; this.color = color; }
    public int id() { return id; }
    public String name() { return name; }
    public PlayerColor color() { return color; }
    public List<Piece> pieces() { return pieces; }
}
