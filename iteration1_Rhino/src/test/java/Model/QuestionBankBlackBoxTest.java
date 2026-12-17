
package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuestionBankBlackBoxTest {

    @TempDir
    Path tempDir;

    private final List<String> answers =
            List.of("Answer A", "Answer B",
                    "Answer C", "Answer D");

    private SqliteQuestionRepository repository() {
        return SqliteQuestionRepository.at(
                tempDir.resolve("questions.db"));
    }

    private void assertRejected(
            SqliteQuestionRepository repo,
            Difficulty difficulty,
            String prompt,
            List<String> options,
            int correctIndex) {

        var before = repo.findAll();

        assertThrows(
                IllegalArgumentException.class,
                () -> repo.add(
                        difficulty, prompt,
                        options, correctIndex));

        assertEquals(before, repo.findAll());
        assertEquals(before, repository().findAll());
    }

    // BB1: Question Input Validation

    @Test
    void questionInputValidation() {

        var repo = repository();
        String prompt = "What is software testing?";

        // Valid difficulty classes
        for (Difficulty level : Difficulty.values()) {

            Question added = repo.add(
                    level, prompt, answers, 0);

            assertTrue(repo.findAll().contains(added));
            assertEquals(level, added.difficulty());
        }

        // Empty question
        assertRejected(repo, Difficulty.EASY,
                "", answers, 0);

        // Whitespace-only question
        assertRejected(repo, Difficulty.EASY,
                "   ", answers, 0);

        // Fewer than four answers
        assertRejected(repo, Difficulty.EASY,
                prompt, List.of("A", "B", "C"), 0);

        // More than four answers
        assertRejected(repo, Difficulty.EASY,
                prompt,
                List.of("A", "B", "C", "D", "E"), 0);

        // Empty answer
        assertRejected(repo, Difficulty.EASY,
                prompt,
                List.of("A", "", "C", "D"), 0);

        // Whitespace-only answer
        assertRejected(repo, Difficulty.EASY,
                prompt,
                List.of("A", "   ", "C", "D"), 0);

        // Invalid correct-answer indices
        assertRejected(repo, Difficulty.EASY,
                prompt, answers, -1);

        assertRejected(repo, Difficulty.EASY,
                prompt, answers, 4);

        // Missing difficulty
        assertRejected(repo, null,
                prompt, answers, 0);

        // Additional implementation constraints

        // Question exceeds maximum length
        assertRejected(repo, Difficulty.EASY,
                "Q".repeat(301), answers, 0);

        // Answer exceeds maximum length
        assertRejected(repo, Difficulty.EASY,
                prompt,
                List.of("A".repeat(121),
                        "B", "C", "D"), 0);

        // Duplicate answers
        assertRejected(repo, Difficulty.EASY,
                prompt,
                List.of("A", "A", "C", "D"), 0);

        // Duplicate answers ignoring case
        assertRejected(repo, Difficulty.EASY,
                prompt,
                List.of("A", "a", "C", "D"), 0);

        // Invalid question format
        assertRejected(repo, Difficulty.EASY,
                "First line\nSecond line",
                answers, 0);

        // Invalid answer format
        assertRejected(repo, Difficulty.EASY,
                prompt,
                List.of("A\tB", "B", "C", "D"), 0);

        // Valid maximum question length
        Question maxPrompt = repo.add(
                Difficulty.EASY,
                "Q".repeat(300), answers, 0);

        assertEquals(300, maxPrompt.prompt().length());

        // Valid maximum answer length
        Question maxAnswer = repo.add(
                Difficulty.EASY,
                prompt,
                List.of("A".repeat(120),
                        "B", "C", "D"), 3);

        assertEquals(
                120, maxAnswer.options().get(0).length());

        assertEquals(3, maxAnswer.correctIndex());

        assertEquals(
                repo.findAll(), repository().findAll());
    }

    // BB2: Question Bank Persistence

    @Test
    void questionBankPersistence() {

        var repo = repository();

        int initialSize = repo.findAll().size();

        // Add a valid question
        Question added = repo.add(
                Difficulty.EASY,
                "Original persistence question",
                answers, 0);

        assertEquals(
                initialSize + 1, repo.findAll().size());

        // Reopen and verify addition
        repo = repository();

        assertTrue(repo.findAll().contains(added));

        // Update all editable question fields
        List<String> updatedAnswers =
                List.of("Option 1", "Option 2",
                        "Option 3", "Option 4");

        Question updated = repo.update(
                added.id(),
                Difficulty.MEDIUM,
                "Updated persistence question",
                updatedAnswers, 2);

        assertEquals(added.id(), updated.id());

        // Reopen and verify update
        repo = repository();

        assertTrue(repo.findAll().contains(updated));

        assertEquals(
                "Updated persistence question",
                updated.prompt());

        assertEquals(
                Difficulty.MEDIUM,
                updated.difficulty());

        assertEquals(
                updatedAnswers, updated.options());

        assertEquals(2, updated.correctIndex());

        // Delete the extra question
        repo.delete(updated.id());

        // Reopen and verify deletion
        repo = repository();

        assertFalse(repo.findAll().stream()
                .anyMatch(q ->
                        q.id().equals(updated.id())));

        assertEquals(
                initialSize, repo.findAll().size());

        // Invalid addition must not persist
        assertRejected(repo, Difficulty.EASY,
                "", answers, 0);

        // Unknown ID operations
        var currentRepo = repo;
        var before = repo.findAll();

        assertThrows(
                IllegalArgumentException.class,
                () -> currentRepo.update(
                        "999999",
                        Difficulty.EASY,
                        "Unknown question",
                        answers, 0));

        assertThrows(
                IllegalArgumentException.class,
                () -> currentRepo.delete("999999"));

        assertEquals(before, repository().findAll());

        // Prepare exactly 30 questions:
        // ten questions per difficulty
        for (Difficulty level : Difficulty.values()) {

            while (repo.findAll().stream()
                    .filter(q -> q.difficulty() == level)
                    .count() > 10) {

                Question extra = repo.findAll().stream()
                        .filter(q ->
                                q.difficulty() == level)
                        .findFirst().orElseThrow();

                repo.delete(extra.id());
            }
        }

        assertEquals(30, repo.findAll().size());

        var minimumBank = repo.findAll();
        var minimumRepo = repo;

        Question protectedQuestion =
                minimumBank.get(0);

        // Deletion below the minimum must fail
        assertThrows(
                IllegalArgumentException.class,
                () -> minimumRepo.delete(
                        protectedQuestion.id()));

        assertEquals(
                minimumBank, repository().findAll());

        // Add multiple questions and verify unique IDs
        repo.add(Difficulty.EASY,
                "First new question", answers, 0);

        repo.add(Difficulty.HARD,
                "Second new question", answers, 1);

        var saved = repository().findAll();

        long uniqueIds = saved.stream()
                .map(Question::id)
                .distinct()
                .count();

        assertEquals((long) saved.size(), uniqueIds);
        assertEquals(32, saved.size());
    }
}
