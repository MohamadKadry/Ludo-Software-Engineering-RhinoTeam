package Model;

import java.util.List;

public final class GameState {
    private final List<Player> players;
    private final Board board;
    private int currentPlayer;
    GameState(List<Player> players, Board board) { this.players = List.copyOf(players); this.board = board; }
    public List<Player> players() { return players; }
    public Board board() { return board; }
    public int currentPlayerIndex() { return currentPlayer; }
    public Player currentPlayer() { return players.get(currentPlayer); }
    void advancePlayer() { currentPlayer = (currentPlayer + 1) % players.size(); }
}
