package Model;

import java.util.*;

/** Validates moves and resolves their landing effects. */
public final class MovementService {
    private final MovementRules rules = new MovementRules();
    /** The defending player, not the attacker, decides to spend their one shield. */
    public record CaptureAttempt(int attackerId, String attackerName, int defenderId, String defenderName,
            int pieceId, boolean defenderComputer) { }
    @FunctionalInterface
    public interface ShieldDecision { boolean use(CaptureAttempt attempt); }
    private final ShieldDecision defense;
    private String shieldMessage;
    private boolean awaitingShield;

    /** Legacy/test callers choose not to spend a shield unless a decision policy is explicitly supplied. */
    public MovementService() { this(attempt -> false); }
    public MovementService(ShieldDecision defense) { this.defense = Objects.requireNonNull(defense); }
    String shieldMessage() { return shieldMessage; }
    boolean awaitingShield() { return awaitingShield; }

    private record CaptureTarget(Player owner, Piece piece) { }
    /** The attacker has already landed. A shield cancels capture, not the move itself. */
    private boolean protectedByShield(Player attacker, CaptureTarget target) {
        if (target == null || !target.owner().shieldAvailable()) return false;
        Player defender = target.owner();
        boolean use;
        awaitingShield = true;
        try {
            use = defense.use(new CaptureAttempt(attacker.id(), attacker.name(), defender.id(), defender.name(),
                target.piece().id(), defender.computer()));
        } finally {
            awaitingShield = false;
        }
        if (!use) return false;
        defender.useShield();
        shieldMessage = defender.name() + " used their shield! Both pieces stay on the same square.";
        return true;
    }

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
        shieldMessage = null;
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
        CaptureTarget captured = capturableOpponent(state, player, destination);
        piece.setProgress(next);
        boolean shielded = protectedByShield(player, captured);
        if (captured != null && !shielded) captured.piece().setProgress(-1);
        state.recordFinisher(player);
        return new MoveResult(true, state.currentPlayer().name() + " moved piece " + (pieceId + 1)
            + (next == 0 ? " to its start square." : " forward " + steps + " steps.")
            + (shielded ? " " + shieldMessage : captured == null ? "" : " An opponent piece returned to its castle."));
    }

    private static int checkedStep(int die) {
        if (die < 1 || die > 6) throw new IllegalArgumentException("The standard die must be 1-6.");
        return die;
    }

    /** Castle release and home movement use the step die; shared-route movement uses the multiplier. */
    private int stepsFor(GameState state, Player player, Piece piece, DiceRoll roll) {
        return piece.inCastle() || inHomePath(state, player, piece) ? roll.step() : roll.boosted();
    }

    private boolean inHomePath(GameState state, Player owner, Piece piece) {
        return !piece.inCastle() && piece.progress() >= state.board().sharedLength(owner.color());
    }

    /**
     * Where each movable piece would go. A partial move (stopped by a Double Block) is offered only when no piece
     * on the board can make a full move. Bringing a piece out of the castle is always offered as well: with a 6
     * the player may choose between leaving the castle and the partial move (teacher, forum 5/12).
     */
    private Map<Integer, Integer> destinations(GameState state, Player player, DiceRoll roll) {
        Map<Integer, Integer> full = new TreeMap<>(), partial = new TreeMap<>(), release = new TreeMap<>();
        for (Piece piece : player.pieces()) {
            int steps = stepsFor(state, player, piece, roll);
            rules.plan(state, player, piece, steps).ifPresent(plan ->
                (piece.inCastle() ? release : plan.full() ? full : partial).put(piece.id(), plan.destination()));
        }
        Map<Integer, Integer> result = new TreeMap<>(full.isEmpty() ? partial : full);
        result.putAll(release);
        return result;
    }

    /** A simple computer strategy: finish, capture an unshielded piece, release a piece, then advance. */
    int computerChoice(GameState state, int playerId, DiceRoll roll) {
        Player player = state.players().get(playerId);
        return destinations(state, player, roll).entrySet().stream()
            .max(Comparator.<Map.Entry<Integer, Integer>>comparingInt(entry -> {
                int next = entry.getValue();
                Piece piece = player.pieces().get(entry.getKey());
                CaptureTarget target = capturableOpponent(state, player, state.board().pieceSquare(player.color(), next));
                int score = next == state.board().finishProgress(player.color()) ? 10000
                    : target != null && !target.owner().shieldAvailable() ? 5000
                    : target != null ? 2500 : piece.inCastle() ? 1000 : 0;
                return score + next;
            }).thenComparingInt(entry -> -entry.getKey()))
            .orElseThrow(() -> new IllegalStateException("Computer has no legal move.")).getKey();
    }

    /**
     * Moves a piece back along its own path by up to {@code steps} squares (surprises; later questions).
     * A Double Block stops backward movement too (V2 page 3): the piece stops on the square before it.
     * The piece never goes back past its start square. Landing captures a single opponent piece on an
     * unprotected square, as any landing does. Returns how many squares it actually moved.
     */
    public int moveBack(GameState state, int playerId, int pieceId, int steps) {
        shieldMessage = null;
        if (steps < 0) throw new IllegalArgumentException("Steps back must not be negative.");
        Player owner = state.players().get(playerId);
        Piece piece = owner.pieces().get(pieceId);
        if (piece.inCastle()) return 0;
        int from = piece.progress(), to = from;
        while (to > 0 && from - to < steps && !MovementRules.hasOpposingBlock(state, owner, to - 1)) to--;
        if (to == from) return 0;
        Square destination = state.board().pieceSquare(owner.color(), to);
        CaptureTarget captured = to < state.board().sharedLength(owner.color()) ? capturableOpponent(state, owner, destination) : null;
        piece.setProgress(to);
        if (captured != null && !protectedByShield(owner, captured)) captured.piece().setProgress(-1);
        return from - to;
    }

    /**
     * Moves a piece forward along its own path by up to {@code steps} squares (a right answer to a
     * question). It stops before an opponent's Double Block and never goes past its finish square; a
     * landing captures a single unprotected opponent piece, as any landing does. Reaching the finish
     * counts as finishing. Returns how many squares it actually moved.
     */
    public int moveForward(GameState state, int playerId, int pieceId, int steps) {
        shieldMessage = null;
        if (steps < 0) throw new IllegalArgumentException("Steps forward must not be negative.");
        Player owner = state.players().get(playerId);
        Piece piece = owner.pieces().get(pieceId);
        if (piece.inCastle()) return 0;
        int finish = state.board().finishProgress(owner.color());
        int from = piece.progress(), to = from;
        while (to < finish && to - from < steps && !MovementRules.hasOpposingBlock(state, owner, to + 1)) to++;
        if (to == from) return 0;
        Square destination = state.board().pieceSquare(owner.color(), to);
        CaptureTarget captured = to < state.board().sharedLength(owner.color()) ? capturableOpponent(state, owner, destination) : null;
        piece.setProgress(to);
        if (captured != null && !protectedByShield(owner, captured)) captured.piece().setProgress(-1);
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

    private CaptureTarget capturableOpponent(GameState state, Player mover, Square destination) {
        if (destination.type().protectsFromCapture()) return null;
        CaptureTarget target = null;
        for (Player opponent : state.players()) {
            if (opponent == mover) continue;
            for (Piece piece : opponent.pieces()) {
                if (MovementRules.onSharedRoute(state.board(), opponent, piece) && state.board().atProgress(opponent.color(), piece.progress())
                        .cell().equals(destination.cell())) {
                    if (target != null) return null;
                    target = new CaptureTarget(opponent, piece);
                }
            }
        }
        return target;
    }

}
