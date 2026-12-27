package Model;

import java.util.List;
import java.util.Objects;

/** One player's immutable results. Practice never changes the original match. */
public record LearningReport(List<Attempt> attempts) {
    public LearningReport {
        attempts = List.copyOf(attempts);
    }

    public record Attempt(int playerId, Question question, int choice) {
        public Attempt {
            Objects.requireNonNull(question);
            if (playerId < 0 || playerId >= 4 || choice < -1 || choice >= question.options().size())
                throw new IllegalArgumentException("Invalid attempt");
        }
        public boolean timedOut() { return choice == -1; }
        public boolean correct() { return !timedOut() && question.isCorrect(choice); }
    }

    public static LearningReport forPlayer(List<Attempt> log, int player) {
        return new LearningReport(log.stream().filter(a -> a.playerId() == player).toList());
    }

    public LearningReport level(Difficulty level) {
        return new LearningReport(attempts.stream().filter(a -> a.question().difficulty() == level).toList());
    }

    public int total() { return attempts.size(); }
    public int correct() { return (int) attempts.stream().filter(Attempt::correct).count(); }
    public int timeouts() { return (int) attempts.stream().filter(Attempt::timedOut).count(); }
    public String accuracy() {
        return total() == 0 ? "–" : Math.round(100.0 * correct() / total()) + "%";
    }
    public List<Attempt> missed() {
        return attempts.stream().filter(a -> !a.correct()).toList();
    }
}
