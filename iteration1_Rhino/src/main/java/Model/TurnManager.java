package Model;

import java.util.List;
import java.util.Objects;

public final class TurnManager {
    private final GameState state;
    private final Die die;
    private final MovementService movement;
    private final GameClock clock;
    private TurnPhase phase = TurnPhase.READY_TO_ROLL;
    private int sixes, lastRoll, lastRollPlayer = -1;
    private List<Integer> available = List.of();
    private long finishedAt;
    private String message;
    public TurnManager(GameState state, Die die, MovementService movement, GameClock clock) {
        this.state = Objects.requireNonNull(state); this.die = Objects.requireNonNull(die);
        this.movement = Objects.requireNonNull(movement); this.clock = Objects.requireNonNull(clock);
        message = state.currentPlayer().name() + " starts. Roll the die.";
    }
    public MoveResult roll() {
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase != TurnPhase.READY_TO_ROLL) return reject("Choose an eligible piece before rolling again.");
        int result = die.roll();
        if (result < 1 || result > 6) return reject("The die returned an invalid value. No game data was changed.");
        lastRoll = result; lastRollPlayer = state.currentPlayerIndex();
        String player = state.currentPlayer().name();
        if (result == 6 && sixes == 2) {
            advance();
            return accept(player + " rolled a third consecutive 6. This roll is cancelled; earlier moves stay. " + nextPrompt());
        }
        sixes = result == 6 ? sixes + 1 : 0;
        available = movement.availablePieces(state, state.currentPlayerIndex(), result);
        if (available.isEmpty()) {
            if (result != 6) advance();
            return accept(player + " rolled " + result + ": no move is supported by this release. "
                + (result == 6 ? "The 6 still grants another roll." : nextPrompt()));
        }
        phase = TurnPhase.AWAITING_SELECTION;
        return accept(player + " rolled " + result + ". Choose a highlighted piece or its button.");
    }
    public MoveResult selectPiece(int playerId, int pieceId) {
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase != TurnPhase.AWAITING_SELECTION) return reject("Roll the die before selecting a piece.");
        MoveResult result = movement.move(state, playerId, pieceId, lastRoll);
        if (!result.accepted()) return reject(result.message());
        phase = TurnPhase.READY_TO_ROLL; available = List.of();
        if (state.finished()) {
            phase = TurnPhase.FINISHED;
            sixes = 0;
            finishedAt = clock.elapsedSeconds();
            return accept(result.message() + " Match complete.");
        }
        boolean extraRoll = lastRoll == 6 && !state.hasRank(state.currentPlayer());
        if (!extraRoll) advance();
        return accept(result.message() + " " + (extraRoll ? "The 6 grants another roll." : nextPrompt()));
    }
    private String nextPrompt() { return state.currentPlayer().name() + " can roll now."; }
    private void advance() { state.advancePlayer(); sixes = 0; available = List.of(); phase = TurnPhase.READY_TO_ROLL; }
    private MoveResult accept(String text) { message = text; return new MoveResult(true, text); }
    private MoveResult reject(String text) { message = text; return new MoveResult(false, text); }
    public GameSnapshot snapshot() {
        List<GameSnapshot.PlayerView> players = state.players().stream().map(p -> new GameSnapshot.PlayerView(
            p.id(), p.name(), p.color(), p.pieces().stream().map(piece -> new GameSnapshot.PieceView(piece.id(), piece.progress())).toList())).toList();
        return new GameSnapshot(state.board(), players, state.currentPlayerIndex(), phase, lastRoll,
            lastRollPlayer, sixes, available, phase == TurnPhase.FINISHED ? finishedAt : clock.elapsedSeconds(),
            message, state.ranking());
    }
}
