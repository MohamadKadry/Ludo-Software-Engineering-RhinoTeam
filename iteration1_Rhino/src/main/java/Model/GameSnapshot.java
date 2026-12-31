package Model;

import java.util.List;

/** Immutable data sent to View. Piece positions cannot be changed through this snapshot. */
public record GameSnapshot(Board board, List<PlayerView> players, int currentPlayer,
        TurnPhase phase, int lastRoll, int lastRollPlayer, int consecutiveSixes,
        List<Integer> availablePieces, long elapsedSeconds, String message, List<Integer> ranking,
        DiceKind diceKind, DiceRoll lastDice, SurpriseOutcome lastSurprise, List<PieceRef> surpriseTargets,
        List<Integer> losesNextTurn, boolean bonusRollNext, Question question, AnswerOutcome lastAnswer) {
    public GameSnapshot {
        java.util.Objects.requireNonNull(diceKind, "diceKind");
        surpriseTargets = List.copyOf(surpriseTargets);
        losesNextTurn = List.copyOf(losesNextTurn);
        players = List.copyOf(players);
        availablePieces = List.copyOf(availablePieces);
        ranking = List.copyOf(ranking);
    }
    /** Without questions; kept for callers written before the question step. */
    public GameSnapshot(Board board, List<PlayerView> players, int currentPlayer, TurnPhase phase, int lastRoll,
            int lastRollPlayer, int consecutiveSixes, List<Integer> availablePieces, long elapsedSeconds, String message,
            List<Integer> ranking, DiceKind diceKind, DiceRoll lastDice, SurpriseOutcome lastSurprise,
            List<PieceRef> surpriseTargets, List<Integer> losesNextTurn, boolean bonusRollNext) {
        this(board, players, currentPlayer, phase, lastRoll, lastRollPlayer, consecutiveSixes, availablePieces, elapsedSeconds,
            message, ranking, diceKind, lastDice, lastSurprise, surpriseTargets, losesNextTurn, bonusRollNext, null, null);
    }
    /** The result of the last answered question: who, whether it was right, and how far the piece moved (+ forward, - back). */
    public record AnswerOutcome(int playerId, String questionId, boolean correct, int moved) { }
    /** Standard dice; kept for callers written before the boost dice. */
    public GameSnapshot(Board board, List<PlayerView> players, int currentPlayer, TurnPhase phase, int lastRoll,
            int lastRollPlayer, int consecutiveSixes, List<Integer> availablePieces, long elapsedSeconds,
            String message, List<Integer> ranking) {
        this(board, players, currentPlayer, phase, lastRoll, lastRollPlayer, consecutiveSixes, availablePieces,
            elapsedSeconds, message, ranking, DiceKind.STANDARD, lastRoll >= 1 && lastRoll <= 6 ? DiceRoll.standard(lastRoll) : null,
            null, List.of(), List.of(), false, null, null);
    }
    public boolean finished() { return phase == TurnPhase.FINISHED; }
    public record PieceView(int id, int progress, Integer landing) {
        public PieceView(int id, int progress) { this(id, progress, null); }
        public boolean inCastle() { return progress == -1; } }
    public record PlayerView(int id, String name, PlayerColor color, List<PieceView> pieces,
            boolean computer, boolean shieldAvailable) {
        public PlayerView(int id, String name, PlayerColor color, List<PieceView> pieces) {
            this(id, name, color, pieces, false, true);
        }
        public PlayerView { pieces = List.copyOf(pieces); }
    }
}
