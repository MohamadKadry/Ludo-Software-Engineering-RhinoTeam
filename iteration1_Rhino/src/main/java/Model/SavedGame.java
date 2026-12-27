package Model;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A snapshot of a game in progress that can be written to a file and played on later (Memento).
 * It is taken only at the start of a roll, when no question, surprise or piece choice is open,
 * so it holds just what is needed to rebuild that moment exactly.
 *
 * @param settings     the rules: a level, or custom rules (board, question and surprise squares, timer, dice)
 * @param boardSeed    the seed the board was built from, so its special squares come back in the same places
 * @param startedAt    when the game began (kept for the history)
 * @param elapsed      seconds played so far
 * @param players      names, colours and where each piece is
 * @param ranking      players who have finished, in order
 * @param turn         whose turn it is and the turn's own state (sixes, UltraBoost extra turn, lost turns)
 */
public record SavedGame(GameSettings settings, long boardSeed, String startedAt, long elapsed,
        List<SavedPlayer> players, List<Integer> ranking, Turn turn, List<LearningReport.Attempt> attempts) {

    public SavedGame(GameSettings settings, long boardSeed, String startedAt, long elapsed,
            List<SavedPlayer> players, List<Integer> ranking, Turn turn) {
        this(settings, boardSeed, startedAt, elapsed, players, ranking, turn, List.of());
    }

    /** A saved game of one of the three levels. */
    public SavedGame(Difficulty level, long boardSeed, String startedAt, long elapsed,
            List<SavedPlayer> players, List<Integer> ranking, Turn turn) {
        this(GameSettings.of(level), boardSeed, startedAt, elapsed, players, ranking, turn);
    }
    /** The board's level (for a custom game, the size of the chosen board). */
    public Difficulty level() { return settings.board(); }

    /** One player: name, colour and the progress of the 4 pieces (-1 = in the castle). */
    public record SavedPlayer(String name, PlayerColor color, List<Integer> progress,
            boolean computer, boolean shieldAvailable) {
        public SavedPlayer(String name, PlayerColor color, List<Integer> progress) {
            this(name, color, progress, false, true);
        }
        public SavedPlayer {
            Objects.requireNonNull(name); Objects.requireNonNull(color);
            progress = List.copyOf(progress);
            if (progress.size() != 4) throw new IllegalArgumentException("A player has 4 pieces.");
        }
    }

    /** The turn state kept by TurnManager. */
    public record Turn(int currentPlayer, int sixes, boolean bonusRollNext, boolean sixPendingAfterBonus,
            Set<Integer> losesNextTurn, Set<Integer> ultraTurnOnStart) {
        public Turn { losesNextTurn = Set.copyOf(losesNextTurn); ultraTurnOnStart = Set.copyOf(ultraTurnOnStart); }
    }

    public SavedGame {
        Objects.requireNonNull(settings); Objects.requireNonNull(startedAt); Objects.requireNonNull(turn);
        attempts = List.copyOf(attempts);
        for (var a : attempts) if (a.playerId() >= players.size())
            throw new IllegalArgumentException("Unknown player in learning report");
        players = List.copyOf(players); ranking = List.copyOf(ranking);
        if (players.size() < 2 || players.size() > 4) throw new IllegalArgumentException("A saved game has 2 to 4 players.");
        if (turn.currentPlayer() < 0 || turn.currentPlayer() >= players.size()) throw new IllegalArgumentException("Unknown current player.");
    }

    /** The players as the setup screen would give them, to rebuild the game. */
    public List<PlayerSpec> specs() { return players.stream().map(p -> new PlayerSpec(p.name(), p.color(), p.computer())).toList(); }

    /** Rebuilds the game state: the same board (from the seed), the pieces where they were, the ranking and the turn. */
    public GameState rebuild() {
        GameState state = GameFactory.create(specs(), settings, new java.util.Random(boardSeed));
        for (int i = 0; i < players.size(); i++) {
            List<Integer> progress = players.get(i).progress();
            state.players().get(i).restoreShield(players.get(i).shieldAvailable());
            int finish = state.board().finishProgress(players.get(i).color());
            for (int k = 0; k < 4; k++) {
                int p = progress.get(k);
                if (p < -1 || p > finish) throw new IllegalArgumentException("A saved piece is outside the board.");
                state.players().get(i).pieces().get(k).setProgress(p);
            }
        }
        state.restore(ranking, turn.currentPlayer());
        return state;
    }
}
