package Model;

import java.util.*;

/** Validates moves and resolves their landing effects. */
public final class MovementService {
    public List<Integer> availablePieces(GameState state, int playerId, int die) {
        if (die < 1 || die > 6) throw new IllegalArgumentException("The standard die must be 1-6.");
        Player player = state.players().get(playerId);
        return player.pieces().stream().filter(piece -> piece.inCastle() ? die == 6 : piece.progress() + die <= 51)
            .map(Piece::id).toList();
    }
    public MoveResult move(GameState state, int playerId, int pieceId, int die) {
        if (playerId != state.currentPlayerIndex()) return new MoveResult(false, "Only the current player can move.");
        if (pieceId < 0 || pieceId >= 4) return new MoveResult(false, "Choose one of your four pieces.");
        Piece piece = state.currentPlayer().pieces().get(pieceId);
        if (!availablePieces(state, playerId, die).contains(pieceId)) {
            String reason = piece.inCastle() ? "A piece can leave its castle only on a 6."
                : "That move enters the home path. Home movement is available in Iteration 2; choose another supported move.";
            return new MoveResult(false, reason);
        }
        int next = piece.inCastle() ? 0 : piece.progress() + die;
        Player player = state.currentPlayer();
        Square destination = state.board().atProgress(player.color(), next);
        Piece captured = capturableOpponent(state, player, destination);
        piece.setProgress(next);
        if (captured != null) captured.setProgress(-1);
        return new MoveResult(true, state.currentPlayer().name() + " moved piece " + (pieceId + 1)
            + (next == 0 ? " to its start square." : " forward " + die + " steps.")
            + (captured == null ? "" : " An opponent piece returned to its castle."));
    }

    private Piece capturableOpponent(GameState state, Player mover, Square destination) {
        if (destination.type().protectsFromCapture()) return null;
        Piece target = null;
        for (Player opponent : state.players()) {
            if (opponent == mover) continue;
            for (Piece piece : opponent.pieces()) {
                if (!piece.inCastle() && state.board().atProgress(opponent.color(), piece.progress())
                        .cell().equals(destination.cell())) {
                    if (target != null) return null;
                    target = piece;
                }
            }
        }
        return target;
    }
}
