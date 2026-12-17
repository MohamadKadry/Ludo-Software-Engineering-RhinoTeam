
package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuestionBankSeedingTest {

    @TempDir
    Path tempDir;

    @Test
    void seedsAllBuiltInQuestions() {

        Path db = tempDir.resolve("questions.db");

        List<Question> expected =
                QuestionCatalog.inMemory(
                        QuestionCatalog.builtIn()
                ).findAll();

        SqliteQuestionRepository repository =
                SqliteQuestionRepository.at(db);

        assertTrue(Files.exists(db));

        assertEquals(expected.size(),
                repository.findAll().size());

        assertEquals(expected,
                repository.findAll());
    }

    @Test
    void preservesSeededQuestionsAfterReopening() {

        Path db = tempDir.resolve("questions.db");

        SqliteQuestionRepository repository =
                SqliteQuestionRepository.at(db);

        List<Question> expected =
                repository.findAll();

        SqliteQuestionRepository reopened =
                SqliteQuestionRepository.at(db);

        assertEquals(expected, reopened.findAll());
    }

    @Test
    void seededBankHasValidDifficultyDistribution() {

        Path db = tempDir.resolve("questions.db");

        SqliteQuestionRepository repository =
                SqliteQuestionRepository.at(db);

        List<Question> questions =
                repository.findAll();

        for (Difficulty difficulty : Difficulty.values()) {

            long count = questions.stream()
                    .filter(q -> q.difficulty() == difficulty)
                    .count();

            assertTrue(count >= 10,
                    "Not enough questions for " + difficulty);
        }
    }
}
