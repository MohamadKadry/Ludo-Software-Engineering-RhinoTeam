package Model;

import java.util.List;
import java.util.Objects;

public final class TurnManager {
    private final GameState state;
    private final DiceStrategy dice;
    private final MovementService movement;
    private final GameClock clock;
    private TurnPhase phase = TurnPhase.READY_TO_ROLL;
    private int sixes, lastRoll, lastRollPlayer = -1;
    private DiceRoll lastDice;
    private List<Integer> available = List.of();
    private long finishedAt;
    private String message;
    /** Standard dice only (Easy); kept for existing callers and tests. */
    public TurnManager(GameState state, Die die, MovementService movement, GameClock clock) {
        this(state, new StandardDiceStrategy(die), movement, clock);
    }
    /** Strategy pattern context: the dice strategy decides how a turn's dice are rolled. */
    public TurnManager(GameState state, DiceStrategy dice, MovementService movement, GameClock clock) {
        this.state = Objects.requireNonNull(state); this.dice = Objects.requireNonNull(dice);
        this.movement = Objects.requireNonNull(movement); this.clock = Objects.requireNonNull(clock);
        message = state.currentPlayer().name() + " starts. Roll the die.";
    }
    public MoveResult roll() {
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase != TurnPhase.READY_TO_ROLL) return reject("Choose an eligible piece before rolling again.");
        DiceRoll rolled;
        try {
            rolled = dice.roll();
        } catch (IllegalArgumentException invalid) {
            return reject("The dice returned an invalid value. No game data was changed.");
        }
        if (rolled == null || rolled.kind() != dice.kind())
            return reject("The dice returned an invalid value. No game data was changed.");
        int result = rolled.step();
        lastRoll = result; lastDice = rolled; lastRollPlayer = state.currentPlayerIndex();
        String player = state.currentPlayer().name();
        if (result == 6 && sixes == 2) {
            advance();
            return accept(player + " rolled a third consecutive 6. This roll is cancelled; earlier moves stay. " + nextPrompt());
        }
        sixes = result == 6 ? sixes + 1 : 0;
        available = movement.availablePieces(state, state.currentPlayerIndex(), rolled);
        String what = player + " rolled " + describe(rolled);
        if (available.isEmpty()) {
            if (result != 6) advance();
            return accept(what + ": no piece can move. "
                + (result == 6 ? "The 6 still grants another roll." : nextPrompt()));
        }
        phase = TurnPhase.AWAITING_SELECTION;
        return accept(what + ". Choose a highlighted piece or its button.");
    }
    /** "4" for the standard dice; "4 and Boost 3 (4 x 2 = 8)" with a boost die. */
    private static String describe(DiceRoll roll) {
        if (!roll.kind().hasBoost()) return Integer.toString(roll.step());
        return roll.step() + " and " + roll.kind() + " " + roll.boostFace()
            + " (" + roll.step() + " x " + roll.multiplier() + " = " + roll.boosted() + ")";
    }
    public MoveResult selectPiece(int playerId, int pieceId) {
        if (phase == TurnPhase.FINISHED) return new MoveResult(false, "This game has ended.");
        if (phase != TurnPhase.AWAITING_SELECTION) return reject("Roll the die before selecting a piece.");
        MoveResult result = movement.move(state, playerId, pieceId, lastDice);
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
            message, state.ranking(), dice.kind(), lastDice);
    }
}
