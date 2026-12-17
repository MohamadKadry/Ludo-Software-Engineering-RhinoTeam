
package Model;

import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.io.*;

public final class SqliteQuestionRepository
        implements QuestionRepository {

    private final Path file;
    private final QuestionVault vault =
            QuestionVault.standard();

    private SqliteQuestionRepository(Path file) {
        this.file = file.toAbsolutePath();
    }

    public static SqliteQuestionRepository at(Path file) {
        SqliteQuestionRepository repository =
                new SqliteQuestionRepository(file);

        repository.initialize();
        return repository;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(
                "jdbc:sqlite:" + file);
    }

    private void initialize() {
        try {
            Files.createDirectories(file.getParent());

            try (Connection connection = connect()) {
                connection.setAutoCommit(false);

                try {
                    boolean exists;

                    try (PreparedStatement check =
                            connection.prepareStatement(
                                "SELECT name FROM sqlite_master "
                                + "WHERE type='table' AND name='questions'");
                         ResultSet result = check.executeQuery()) {

                        exists = result.next();
                    }

                    if (!exists) {
                        try (Statement statement =
                                connection.createStatement()) {

                            statement.executeUpdate("""
                                CREATE TABLE questions (
                                    id TEXT PRIMARY KEY NOT NULL,
                                    difficulty TEXT NOT NULL
                                    CHECK (difficulty IN
                                    ('EASY','MEDIUM','HARD')),
                                    encrypted_content BLOB NOT NULL
                                )
                                """);

                            statement.executeUpdate("""
                                CREATE INDEX idx_questions_difficulty
                                ON questions(difficulty)
                                """);
                        }

                        Path oldFile =
                                file.resolveSibling("questions.dat");

                        List<Question> initial =
                                Files.exists(oldFile)
                                ? QuestionCatalog.at(oldFile).findAll()
                                : QuestionCatalog.builtIn();

                        writeAll(connection, initial);
                    }

                    new QuestionBank(readAll(connection));
                    connection.commit();

                } catch (SQLException | RuntimeException e) {
                    connection.rollback();
                    throw e;
                }
            }

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    private byte[] encrypt(Question q) {
        List<String> fields = new ArrayList<>();

        fields.add(q.id());
        fields.add(q.difficulty().name());
        fields.add(q.prompt());
        fields.addAll(q.options());
        fields.add(String.valueOf(q.correctIndex()));

        return vault.seal(String.join("\t", fields));
    }

    private Question decrypt(byte[] data) {
        String[] fields = vault.open(data).split("\t", -1);

        if (fields.length != 8) {
            throw new QuestionDataException(
                    "Invalid stored question.");
        }

        return new Question(
                fields[0],
                Difficulty.valueOf(fields[1]),
                fields[2],
                List.of(fields[3], fields[4],
                        fields[5], fields[6]),
                Integer.parseInt(fields[7]));
    }

    private List<Question> readAll(Connection connection)
            throws SQLException {

        List<Question> result = new ArrayList<>();

        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT * FROM questions")) {

            while (rows.next()) {
                Question q = decrypt(
                        rows.getBytes("encrypted_content"));

                if (!q.id().equals(rows.getString("id"))
                        || !q.difficulty().name().equals(
                            rows.getString("difficulty"))) {

                    throw new QuestionDataException(
                            "Question data was modified.");
                }

                result.add(q);
            }
        }

        return QuestionCatalog.inMemory(result).findAll();
    }

    private void writeAll(Connection connection,
                          List<Question> questions)
            throws SQLException {

        new QuestionBank(questions);

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM questions");
        }

        try (PreparedStatement insert =
                connection.prepareStatement(
                    "INSERT INTO questions "
                    + "(id, difficulty, encrypted_content) "
                    + "VALUES (?, ?, ?)")) {

            for (Question q : questions) {
                insert.setString(1, q.id());
                insert.setString(2, q.difficulty().name());
                insert.setBytes(3, encrypt(q));
                insert.addBatch();
            }

            insert.executeBatch();
        }
    }

    @Override
    public synchronized List<Question> findAll() {
        try (Connection connection = connect()) {
            return readAll(connection);
        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    private synchronized <T> T change(
            java.util.function.Function<QuestionCatalog, T> action) {

        try (Connection connection = connect()) {
            connection.setAutoCommit(false);

            try {
                QuestionCatalog catalog =
                        QuestionCatalog.inMemory(readAll(connection));

                T result = action.apply(catalog);

                writeAll(connection, catalog.findAll());
                connection.commit();

                return result;

            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }

        } catch (SQLException e) {
            throw databaseError(e);
        }
    }

    @Override
    public Question add(Difficulty difficulty,
                        String prompt,
                        List<String> answers,
                        int correctIndex) {

        return change(catalog -> catalog.add(
                difficulty, prompt, answers, correctIndex));
    }

    @Override
    public Question update(String id,
                           Difficulty difficulty,
                           String prompt,
                           List<String> answers,
                           int correctIndex) {

        return change(catalog -> catalog.update(
                id, difficulty, prompt, answers, correctIndex));
    }

    @Override
    public void delete(String id) {
        change(catalog -> {
            catalog.delete(id);
            return null;
        });
    }

    public QuestionBank bank() {
        return new QuestionBank(findAll());
    }

    public Optional<Path> location() {
        return Optional.of(file);
    }

    private static QuestionDataException databaseError(
            SQLException e) {

        return new QuestionDataException(
                "Question database error: " + e.getMessage());
    }
public static SqliteQuestionRepository restoreBuiltIn(Path file) {
    SqliteQuestionRepository repository =
            new SqliteQuestionRepository(file);

    if (!Files.isRegularFile(repository.file)) {
        throw new QuestionDataException(
                "Question database does not exist.");
    }

    repository.restoreBuiltIn();
    return repository;
}
public synchronized void restoreBuiltIn() {
    try (Connection connection = connect()) {
        connection.setAutoCommit(false);

        try {
            writeAll(connection, QuestionCatalog.builtIn());
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        }

    } catch (SQLException e) {
        throw databaseError(e);
    }
}


}
