package Model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.*;
import java.util.*;

/** Local, cumulative question usage data, independent of the question bank and match history. */
public final class QuestionStatisticsStore {
    public enum Outcome { CORRECT, WRONG, TIMEOUT }

    public record Counts(long shown, long correct, long wrong, long timeouts) {
        public static final Counts EMPTY = new Counts(0, 0, 0, 0);
        public long completed() { return correct + wrong + timeouts; }
        /** Empty until at least one answer or timeout is recorded. */
        public Integer accuracy() {
            return completed() == 0 ? null : (int) Math.round(100.0 * correct / completed());
        }
        public Counts plus(Counts other) {
            return new Counts(shown + other.shown, correct + other.correct,
                    wrong + other.wrong, timeouts + other.timeouts);
        }
        private Counts add(long seen, long right, long incorrect, long expired) {
            long c = correct + right, w = wrong + incorrect, t = timeouts + expired;
            return new Counts(Math.max(shown + seen, c + w + t), c, w, t);
        }
    }

    public record Row(Question question, Counts counts) { }

    private final Path file;
    private final Map<String, Counts> memory = new HashMap<>();

    private QuestionStatisticsStore(Path file) { this.file = file; }
    public static QuestionStatisticsStore at(Path file) {
        return new QuestionStatisticsStore(Objects.requireNonNull(file).toAbsolutePath());
    }
    public static QuestionStatisticsStore inMemory() { return new QuestionStatisticsStore(null); }

    /** Count a question when its actual dialog opens, not when it is queued during animation. */
    public synchronized void recordShown(Question question) {
        increment(question, 1, 0, 0, 0);
    }

    /** Count an accepted game answer once. A timeout counts towards the accuracy denominator. */
    public synchronized void recordResult(Question question, Outcome outcome) {
        Objects.requireNonNull(outcome);
        increment(question, 0, outcome == Outcome.CORRECT ? 1 : 0,
                outcome == Outcome.WRONG ? 1 : 0, outcome == Outcome.TIMEOUT ? 1 : 0);
    }

    /** All current questions, including those that have never been asked. */
    public synchronized List<Row> rows(List<Question> questions) {
        Map<String, Counts> values = memory;
        if (file != null) {
            values = new HashMap<>();
            try (Connection connection = connect();
                 Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT fingerprint, shown, correct, wrong, timeouts FROM question_statistics")) {
                while (rs.next()) values.put(rs.getString(1),
                    new Counts(rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getLong(5)));
            } catch (SQLException e) { throw error(e); }
        }
        List<Row> result = new ArrayList<>();
        for (Question question : questions)
            result.add(new Row(question, values.getOrDefault(fingerprint(question), Counts.EMPTY)));
        return List.copyOf(result);
    }

    public static Counts totals(List<Row> rows) {
        Counts total = Counts.EMPTY;
        for (Row row : rows) total = total.plus(row.counts());
        return total;
    }

    private void increment(Question question, long seen, long right, long wrong, long expired) {
        String key = fingerprint(question);
        if (file == null) {
            memory.put(key, memory.getOrDefault(key, Counts.EMPTY).add(seen, right, wrong, expired));
            return;
        }
        // One atomic upsert: a valid answer can still be counted if the display event was not recorded.
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement("""
                 INSERT INTO question_statistics(fingerprint, shown, correct, wrong, timeouts)
                 VALUES (?, MAX(?, ? + ? + ?), ?, ?, ?)
                 ON CONFLICT(fingerprint) DO UPDATE SET
                   shown = MAX(shown + ?, correct + wrong + timeouts + ? + ? + ?),
                   correct = correct + ?, wrong = wrong + ?, timeouts = timeouts + ?
                 """)) {
            statement.setString(1, key);
            statement.setLong(2, seen); statement.setLong(3, right);
            statement.setLong(4, wrong); statement.setLong(5, expired);
            statement.setLong(6, right); statement.setLong(7, wrong); statement.setLong(8, expired);
            statement.setLong(9, seen); statement.setLong(10, right);
            statement.setLong(11, wrong); statement.setLong(12, expired);
            statement.setLong(13, right); statement.setLong(14, wrong); statement.setLong(15, expired);
            statement.executeUpdate();
        } catch (SQLException e) { throw error(e); }
    }

    private Connection connect() throws SQLException {
        try { Files.createDirectories(file.getParent()); }
        catch (IOException e) { throw new UncheckedIOException("Cannot create question statistics folder.", e); }
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS question_statistics (
                    fingerprint TEXT PRIMARY KEY NOT NULL,
                    shown INTEGER NOT NULL CHECK(shown >= 0),
                    correct INTEGER NOT NULL CHECK(correct >= 0),
                    wrong INTEGER NOT NULL CHECK(wrong >= 0),
                    timeouts INTEGER NOT NULL CHECK(timeouts >= 0),
                    CHECK(shown >= correct + wrong + timeouts)
                )
                """);
            return connection;
        } catch (SQLException e) {
            try { connection.close(); } catch (SQLException close) { e.addSuppressed(close); }
            throw e;
        }
    }

    // Include the whole question, not only its reusable ID: an edited question gets its own statistics.
    // Length-prefix the fields to avoid collisions caused by separators in the text.
    private static String fingerprint(Question question) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            List<String> fields = new ArrayList<>(List.of(question.id(), question.difficulty().name(), question.prompt()));
            fields.addAll(question.options());
            fields.add(Integer.toString(question.correctIndex()));
            for (String field : fields) {
                byte[] bytes = field.getBytes(StandardCharsets.UTF_8);
                digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array());
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private static QuestionDataException error(SQLException e) {
        return new QuestionDataException("Question statistics database error: " + e.getMessage());
    }
}
