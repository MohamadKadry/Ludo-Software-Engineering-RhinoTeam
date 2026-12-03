package Model;

import java.util.*;

/** Validates moves and resolves their landing effects. */
public final class MovementService {
    /** Standard dice: the same value is used for every piece. */
    public List<Integer> availablePieces(GameState state, int playerId, int die) {
        return availablePieces(state, playerId, DiceRoll.standard(checkedStep(die)));
    }
    /**
     * Pieces that can move with this roll: a castle piece on a step 6, a home-path piece by the step die,
     * and a shared-route piece by the multiplied result (none when the multiplier is 0).
     */
    public List<Integer> availablePieces(GameState state, int playerId, DiceRoll roll) {
        Objects.requireNonNull(roll, "roll");
        if (state.finished() || state.hasRank(state.players().get(playerId))) return List.of();
        return destinations(state, state.players().get(playerId), roll).keySet().stream().toList();
    }
    public MoveResult move(GameState state, int playerId, int pieceId, int die) {
        return move(state, playerId, pieceId, DiceRoll.standard(checkedStep(die)));
    }
    public MoveResult move(GameState state, int playerId, int pieceId, DiceRoll roll) {
        Objects.requireNonNull(roll, "roll");
        if (state.finished()) return new MoveResult(false, "This game has ended.");
        if (playerId != state.currentPlayerIndex()) return new MoveResult(false, "Only the current player can move.");
        if (pieceId < 0 || pieceId >= 4) return new MoveResult(false, "Choose one of your four pieces.");
        Piece piece = state.currentPlayer().pieces().get(pieceId);
        Player player = state.currentPlayer();
        Integer next = destinations(state, player, roll).get(pieceId);
        if (next == null) {
            String reason = piece.inCastle() ? "A piece can leave its castle only when the step die shows 6."
                : !inHomePath(state, player, piece) && roll.boosted() == 0
                    ? "The " + roll.kind() + " die gave x0, so pieces on the shared route cannot move this turn."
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

    private static int checkedStep(int die) {
        if (die < 1 || die > 6) throw new IllegalArgumentException("The standard die must be 1-6.");
        return die;
    }

    /** Steps this piece may use: the step die in its home path, otherwise the multiplied result. */
    private int stepsFor(GameState state, Player player, Piece piece, DiceRoll roll) {
        return inHomePath(state, player, piece) ? roll.step() : roll.boosted();
    }

    private boolean inHomePath(GameState state, Player owner, Piece piece) {
        return !piece.inCastle() && piece.progress() >= state.board().sharedLength(owner.color());
    }

    private Map<Integer, Integer> destinations(GameState state, Player player, DiceRoll roll) {
        Map<Integer, Integer> full = new LinkedHashMap<>(), partial = new LinkedHashMap<>();
        int finish = state.board().finishProgress(player.color());
        for (Piece piece : player.pieces()) {
            if (piece.inCastle()) {
                // Leaving the castle uses the step die only; the boost result is not used (V2, "Game dice").
                if (roll.step() == 6 && !opposingBlock(state, player, 0)) full.put(piece.id(), 0);
                continue;
            }
            int steps = stepsFor(state, player, piece, roll);
            if (steps == 0) continue;
            int from = piece.progress(), target = from + steps;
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

    /**
     * Moves a piece back along its own path by up to {@code steps} squares (surprises; later questions).
     * A Double Block stops backward movement too (V2 page 3): the piece stops on the square before it.
     * The piece never goes back past its start square. Landing captures a single opponent piece on an
     * unprotected square, as any landing does. Returns how many squares it actually moved.
     */
    public int moveBack(GameState state, int playerId, int pieceId, int steps) {
        if (steps < 0) throw new IllegalArgumentException("Steps back must not be negative.");
        Player owner = state.players().get(playerId);
        Piece piece = owner.pieces().get(pieceId);
        if (piece.inCastle()) return 0;
        int from = piece.progress(), to = from;
        while (to > 0 && from - to < steps && !opposingBlock(state, owner, to - 1)) to--;
        if (to == from) return 0;
        Square destination = state.board().pieceSquare(owner.color(), to);
        Piece captured = to < state.board().sharedLength(owner.color()) ? capturableOpponent(state, owner, destination) : null;
        piece.setProgress(to);
        if (captured != null) captured.setProgress(-1);
        return from - to;
    }

    /**
     * Moves a piece forward along its own path by up to {@code steps} squares (a right answer to a
     * question). It stops before an opponent's Double Block and never goes past its finish square; a
     * landing captures a single unprotected opponent piece, as any landing does. Reaching the finish
     * counts as finishing. Returns how many squares it actually moved.
     */
    public int moveForward(GameState state, int playerId, int pieceId, int steps) {
        if (steps < 0) throw new IllegalArgumentException("Steps forward must not be negative.");
        Player owner = state.players().get(playerId);
        Piece piece = owner.pieces().get(pieceId);
        if (piece.inCastle()) return 0;
        int finish = state.board().finishProgress(owner.color());
        int from = piece.progress(), to = from;
        while (to < finish && to - from < steps && !opposingBlock(state, owner, to + 1)) to++;
        if (to == from) return 0;
        Square destination = state.board().pieceSquare(owner.color(), to);
        Piece captured = to < state.board().sharedLength(owner.color()) ? capturableOpponent(state, owner, destination) : null;
        piece.setProgress(to);
        if (captured != null) captured.setProgress(-1);
        state.recordFinisher(owner);
        return to - from;
    }

    /** The level of the question square the piece stands on, or null when it is not on one. */
    public Difficulty questionLevel(GameState state, int playerId, int pieceId) {
        Player owner = state.players().get(playerId);
        Piece piece = owner.pieces().get(pieceId);
        if (piece.inCastle() || piece.progress() >= state.board().sharedLength(owner.color())) return null;
        Square square = state.board().pieceSquare(owner.color(), piece.progress());
        return square.type() == SquareType.QUESTION ? square.questionDifficulty() : null;
    }

    /** True if the piece stands on a surprise square of the shared route. */
    public boolean onSurprise(GameState state, int playerId, int pieceId) {
        Player owner = state.players().get(playerId);
        Piece piece = owner.pieces().get(pieceId);
        return !piece.inCastle() && piece.progress() < state.board().sharedLength(owner.color())
            && state.board().pieceSquare(owner.color(), piece.progress()).type() == SquareType.SURPRISE;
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
