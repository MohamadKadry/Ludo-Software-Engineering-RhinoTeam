package Model;

import java.util.*;

/** Validates moves and resolves their landing effects. */
public final class MovementService {
    public List<Integer> availablePieces(GameState state, int playerId, int die) {
        if (die < 1 || die > 6) throw new IllegalArgumentException("The standard die must be 1-6.");
        if (state.finished() || state.hasRank(state.players().get(playerId))) return List.of();
        return destinations(state, state.players().get(playerId), die).keySet().stream().toList();
    }
    public MoveResult move(GameState state, int playerId, int pieceId, int die) {
        if (state.finished()) return new MoveResult(false, "This game has ended.");
        if (playerId != state.currentPlayerIndex()) return new MoveResult(false, "Only the current player can move.");
        if (pieceId < 0 || pieceId >= 4) return new MoveResult(false, "Choose one of your four pieces.");
        Piece piece = state.currentPlayer().pieces().get(pieceId);
        if (die < 1 || die > 6) throw new IllegalArgumentException("The standard die must be 1-6.");
        Player player = state.currentPlayer();
        Integer next = destinations(state, player, die).get(pieceId);
        if (next == null) {
            String reason = piece.inCastle() ? "A piece can leave its castle only on a 6."
                : "That move is blocked, would overshoot the finish, or uses a finished piece.";
            return new MoveResult(false, reason);
        }
        int steps = next - piece.progress();
        Square destination = state.board().pieceSquare(player.color(), next);
        Piece captured = capturableOpponent(state, player, destination);
        piece.setProgress(next);
        if (captured != null) captured.setProgress(-1);
        state.recordFinisher(player);
        return new MoveResult(true, state.currentPlayer().name() + " moved piece " + (pieceId + 1)
            + (next == 0 ? " to its start square." : " forward " + steps + " steps.")
            + (captured == null ? "" : " An opponent piece returned to its castle."));
    }

    private Map<Integer, Integer> destinations(GameState state, Player player, int die) {
        Map<Integer, Integer> full = new LinkedHashMap<>(), partial = new LinkedHashMap<>();
        int finish = state.board().finishProgress(player.color());
        for (Piece piece : player.pieces()) {
            if (piece.inCastle()) {
                if (die == 6 && !opposingBlock(state, player, 0)) full.put(piece.id(), 0);
                continue;
            }
            int from = piece.progress(), target = from + die;
            if (target > finish) continue;
            for (int step = from + 1; step <= target; step++) {
                if (opposingBlock(state, player, step)) {
                    if (step > from + 1) partial.put(piece.id(), step - 1);
                    break;
                }
                if (step == target) full.put(piece.id(), target);
            }
        }
        return full.isEmpty() ? partial : full;
    }

    private boolean opposingBlock(GameState state, Player mover, int progress) {
        if (progress >= state.board().sharedLength(mover.color())) return false;
        Cell cell = state.board().atProgress(mover.color(), progress).cell();
        for (Player opponent : state.players()) {
            if (opponent == mover) continue;
            int occupants = 0;
            for (Piece piece : opponent.pieces()) {
                if (onSharedRoute(state, opponent, piece) && state.board().atProgress(opponent.color(), piece.progress())
                        .cell().equals(cell) && ++occupants == 2) return true;
            }
        }
        return false;
    }

    private Piece capturableOpponent(GameState state, Player mover, Square destination) {
        if (destination.type().protectsFromCapture()) return null;
        Piece target = null;
        for (Player opponent : state.players()) {
            if (opponent == mover) continue;
            for (Piece piece : opponent.pieces()) {
                if (onSharedRoute(state, opponent, piece) && state.board().atProgress(opponent.color(), piece.progress())
                        .cell().equals(destination.cell())) {
                    if (target != null) return null;
                    target = piece;
                }
            }
        }
        return target;
    }

    private boolean onSharedRoute(GameState state, Player owner, Piece piece) {
        return !piece.inCastle() && piece.progress() < state.board().sharedLength(owner.color());
    }
}
