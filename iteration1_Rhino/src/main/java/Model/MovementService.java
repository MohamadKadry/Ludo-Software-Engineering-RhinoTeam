package Model;

import java.util.*;

/** Iteration 1 shared-route movement only: no capture, blockade or home-path rules. */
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
        piece.setProgress(next);
        return new MoveResult(true, state.currentPlayer().name() + " moved piece " + (pieceId + 1)
            + (next == 0 ? " to its start square." : " forward " + die + " steps."));
    }
}
