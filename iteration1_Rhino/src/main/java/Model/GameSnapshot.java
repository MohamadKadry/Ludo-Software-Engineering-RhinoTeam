package Model;

import java.util.List;

/** Immutable data sent to View. Piece positions cannot be changed through this snapshot. */
public record GameSnapshot(Board board, List<PlayerView> players, int currentPlayer,
        TurnPhase phase, int lastRoll, int lastRollPlayer, int consecutiveSixes,
        List<Integer> availablePieces, long elapsedSeconds, String message) {
    public GameSnapshot { players = List.copyOf(players); availablePieces = List.copyOf(availablePieces); }
    public record PieceView(int id, int progress) { public boolean inCastle() { return progress == -1; } }
    public record PlayerView(int id, String name, PlayerColor color, List<PieceView> pieces) {
        public PlayerView { pieces = List.copyOf(pieces); }
    }
}
