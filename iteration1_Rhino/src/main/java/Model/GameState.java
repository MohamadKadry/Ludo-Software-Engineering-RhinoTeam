package Model;

import java.util.ArrayList;
import java.util.List;

public final class GameState {
    private final List<Player> players;
    private final Board board;
    private final List<Integer> ranking = new ArrayList<>();
    private int currentPlayer;
    GameState(List<Player> players, Board board) { this.players = List.copyOf(players); this.board = board; }
    public List<Player> players() { return players; }
    public Board board() { return board; }
    public int currentPlayerIndex() { return currentPlayer; }
    public Player currentPlayer() { return players.get(currentPlayer); }
    public List<Integer> ranking() { return List.copyOf(ranking); }
    public boolean finished() { return ranking.size() == players.size(); }
    boolean hasRank(Player player) { return ranking.contains(player.id()); }
    void recordFinisher(Player player) {
        if (hasRank(player) || !player.pieces().stream().allMatch(
                piece -> piece.progress() == board.finishProgress(player.color()))) return;
        ranking.add(player.id());
        if (ranking.size() == players.size() - 1) {
            for (Player remaining : players) {
                if (!hasRank(remaining)) {
                    ranking.add(remaining.id());
                    break;
                }
            }
        }
    }
    /** Puts back a saved ranking and turn (see SavedGame). */
    void restore(java.util.List<Integer> savedRanking, int current) {
        ranking.clear();
        for (int id : savedRanking) {
            if (id < 0 || id >= players.size() || ranking.contains(id)) throw new IllegalArgumentException("Invalid saved ranking.");
            ranking.add(id);
        }
        currentPlayer = current;
    }
    void advancePlayer() {
        if (finished()) return;
        do { currentPlayer = (currentPlayer + 1) % players.size(); }
        while (hasRank(currentPlayer()));
    }
}
