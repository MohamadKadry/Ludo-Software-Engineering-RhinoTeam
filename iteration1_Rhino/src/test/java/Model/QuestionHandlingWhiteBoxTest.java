
package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuestionHandlingWhiteBoxTest {

    @TempDir
    Path tempDir;

    private final List<String> answers =
            List.of("Answer A", "Answer B",
                    "Answer C", "Answer D");

    // WB1: Correct answer index validation

    @Test
    void correctAnswerIndexPaths() {

        String prompt = "Which answer is correct?";

        // Path 1 -> 2 -> 4 -> 6
        assertEquals(
                "Choose the correct answer.",
                QuestionCatalog.problem(
                        prompt, answers, -1));

        // Path 1 -> 2 -> 3 -> 4 -> 6
        assertEquals(
                "Choose the correct answer.",
                QuestionCatalog.problem(
                        prompt, answers, 4));

        // Path 1 -> 2 -> 3 -> 5 -> 6
        assertNull(QuestionCatalog.problem(
                prompt, answers, 0));

        // Upper valid boundary
        assertNull(QuestionCatalog.problem(
                prompt, answers, 3));
    }

    // WB2: Database question integrity

    @Test
    void databaseIntegrityPaths() throws Exception {

        Path db = tempDir.resolve("questions.db");

        var repo = SqliteQuestionRepository.at(db);

        Question original = repo.findAll().get(0);

        // Path 1 -> 2 -> 3 -> 5 -> 6
        assertTrue(repo.findAll().contains(original));

        // Path 1 -> 2 -> 4 -> 6
        try (var connection =
                     DriverManager.getConnection(
                             "jdbc:sqlite:" + db);
             var statement =
                     connection.prepareStatement(
                         "UPDATE questions SET id = ? WHERE id = ?")) {

            statement.setString(1, "999999");
            statement.setString(2, original.id());

            assertEquals(1, statement.executeUpdate());
        }

        var idError = assertThrows(
                QuestionDataException.class,
                () -> repo.findAll());

        assertEquals(
                "Question data was modified.",
                idError.getMessage());

        // Restore the original ID
        try (var connection =
                     DriverManager.getConnection(
                             "jdbc:sqlite:" + db);
             var statement =
                     connection.prepareStatement(
                         "UPDATE questions SET id = ? WHERE id = ?")) {

            statement.setString(1, original.id());
            statement.setString(2, "999999");

            assertEquals(1, statement.executeUpdate());
        }

        assertTrue(repo.findAll().contains(original));

        Difficulty differentDifficulty =
                original.difficulty() == Difficulty.EASY
                        ? Difficulty.MEDIUM
                        : Difficulty.EASY;

        // Path 1 -> 2 -> 3 -> 4 -> 6
        try (var connection =
                     DriverManager.getConnection(
                             "jdbc:sqlite:" + db);
             var statement =
                     connection.prepareStatement(
                         "UPDATE questions SET difficulty = ? WHERE id = ?")) {

            statement.setString(
                    1, differentDifficulty.name());

            statement.setString(2, original.id());

            assertEquals(1, statement.executeUpdate());
        }

        var difficultyError = assertThrows(
                QuestionDataException.class,
                () -> repo.findAll());

        assertEquals(
                "Question data was modified.",
                difficultyError.getMessage());
    }
}
