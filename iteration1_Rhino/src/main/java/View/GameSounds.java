package View;

import Model.GameSnapshot;
import Model.GameSnapshot.PieceView;
import Model.GameSnapshot.PlayerView;
import Model.TurnPhase;
import java.util.function.Consumer;

/**
 * Observer (Worod's GameStatePublisher): listens to each new game state and plays one sound for what just happened.
 * When several things happen in one step, the most important sound wins (a win beats a capture beats a move).
 */
public final class GameSounds implements GameObserver {

    private final Consumer<Sounds.Effect> out;
    private GameSnapshot previous;

    public GameSounds(Consumer<Sounds.Effect> out) { this.out = out; }

    @Override public void onGameStateChanged(GameSnapshot snapshot) {
        Sounds.Effect effect = pick(previous, snapshot);
        previous = snapshot;
        if (effect != null) out.accept(effect);
    }

    /** The sound for going from {@code before} to {@code after}, or null for none (also for a new game). */
    public static Sounds.Effect pick(GameSnapshot before, GameSnapshot after) {
        if (after == null || before == null || before.board() != after.board()) return null;
        if (after.finished() && !before.finished()) return Sounds.Effect.WIN;
        if (after.ranking().size() > before.ranking().size()) return Sounds.Effect.FINISH;
        if (anyKnockedBack(before, after)) return Sounds.Effect.CAPTURE;
        if (after.lastAnswer() != null && after.lastAnswer() != before.lastAnswer())
            return after.lastAnswer().correct() ? Sounds.Effect.RIGHT : Sounds.Effect.WRONG;
        if (after.lastSurprise() != null && after.lastSurprise() != before.lastSurprise()) return Sounds.Effect.SURPRISE;
        if (after.phase() == TurnPhase.AWAITING_ANSWER && before.phase() != TurnPhase.AWAITING_ANSWER) return Sounds.Effect.QUESTION;
        if (anyMoved(before, after)) return Sounds.Effect.MOVE;
        if (after.lastDice() != null && after.lastDice() != before.lastDice()) return Sounds.Effect.DICE;
        return null;
    }

    private static boolean anyKnockedBack(GameSnapshot before, GameSnapshot after) {
        for (int p = 0; p < after.players().size(); p++) {
            PlayerView a = after.players().get(p), b = before.players().get(p);
            if (p == before.currentPlayer()) continue;   // the mover's own pieces are not "captured"
            for (int k = 0; k < a.pieces().size(); k++) {
                PieceView pa = a.pieces().get(k), pb = b.pieces().get(k);
                if (pa.progress() < pb.progress()) return true;
            }
        }
        return false;
    }

    private static boolean anyMoved(GameSnapshot before, GameSnapshot after) {
        for (int p = 0; p < after.players().size(); p++)
            for (int k = 0; k < after.players().get(p).pieces().size(); k++)
                if (after.players().get(p).pieces().get(k).progress() != before.players().get(p).pieces().get(k).progress()) return true;
        return false;
    }
}
