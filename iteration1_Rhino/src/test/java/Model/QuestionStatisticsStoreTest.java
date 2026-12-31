package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static Model.QuestionStatisticsStore.Outcome.*;

class QuestionStatisticsStoreTest {
    @TempDir Path temp;
    private static final Question A = new Question("1", Difficulty.EASY, "What is a model?",
            List.of("A", "B", "C", "D"), 0);
    private static final Question B = new Question("2", Difficulty.HARD, "What is a port?",
            List.of("A", "B", "C", "D"), 1);

    private QuestionStatisticsStore repository() {
        return QuestionStatisticsStore.at(temp.resolve("question-statistics.db"));
    }

    @Test void includesUnaskedQuestionsWithNoAccuracy() {
        var rows = repository().rows(List.of(A, B));
        assertEquals(2, rows.size());
        assertEquals(QuestionStatisticsStore.Counts.EMPTY, rows.get(0).counts());
        assertNull(rows.get(0).counts().accuracy());
    }

    @Test void countsActualDisplaysAndAcceptedAnswersIndependently() {
        var repo = repository();
        for (int i = 0; i < 4; i++) repo.recordShown(A);
        repo.recordResult(A, CORRECT);
        repo.recordResult(A, WRONG);
        repo.recordResult(A, TIMEOUT);
        var counts = repo.rows(List.of(A)).get(0).counts();
        assertEquals(new QuestionStatisticsStore.Counts(4, 1, 1, 1), counts);
        assertEquals(3, counts.completed());
        assertEquals(33, counts.accuracy());
    }

    @Test void keepsCountsOnRestartAndSeparatesQuestions() {
        var repo = repository();
        repo.recordShown(A);
        repo.recordResult(A, CORRECT);
        repo.recordShown(B);
        repo.recordResult(B, WRONG);
        var rows = repository().rows(List.of(A, B));
        assertEquals(new QuestionStatisticsStore.Counts(1, 1, 0, 0), rows.get(0).counts());
        assertEquals(new QuestionStatisticsStore.Counts(1, 0, 1, 0), rows.get(1).counts());
        assertEquals(50, QuestionStatisticsStore.totals(rows).accuracy());
        repository().recordResult(B, TIMEOUT);
        assertEquals(new QuestionStatisticsStore.Counts(2, 0, 1, 1), repository().rows(List.of(B)).get(0).counts());
    }

    @Test void changedQuestionsAndReusedIdsDoNotInheritUnrelatedStatistics() {
        var repo = repository();
        repo.recordResult(A, CORRECT);
        Question edited = new Question(A.id(), A.difficulty(), "Edited question", A.options(), A.correctIndex());
        Question changedAnswer = new Question(A.id(), A.difficulty(), A.prompt(), A.options(), 1);
        assertEquals(QuestionStatisticsStore.Counts.EMPTY, repo.rows(List.of(edited)).get(0).counts());
        assertEquals(QuestionStatisticsStore.Counts.EMPTY, repo.rows(List.of(changedAnswer)).get(0).counts());
        assertEquals(1, repo.rows(List.of(A)).get(0).counts().correct());
        assertTrue(repo.rows(List.of()).isEmpty());
    }

    @Test void noPlainQuestionTextOrAnswersAreWritten() throws Exception {
        var repo = repository();
        Question q = new Question("39", Difficulty.HARD, "Private question example",
                List.of("Private answer A", "Private answer B", "Private answer C", "Private answer D"), 0);
        repo.recordResult(q, CORRECT);
        String raw = new String(Files.readAllBytes(temp.resolve("question-statistics.db")),
                java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(raw.contains(q.prompt()));
        for (String answer : q.options()) assertFalse(raw.contains(answer));
    }

    @Test void corruptDatabaseFailsWithoutReplacingIt() throws Exception {
        Path db = temp.resolve("question-statistics.db");
        byte[] original = {1, 2, 3, 4, 5};
        Files.write(db, original);
        assertThrows(QuestionDataException.class, () -> repository().rows(List.of(A)));
        assertArrayEquals(original, Files.readAllBytes(db));
    }

    @Test void inMemoryStatisticsFollowSameRules() {
        var repo = QuestionStatisticsStore.inMemory();
        repo.recordShown(A);
        repo.recordResult(A, CORRECT);
        repo.recordResult(A, TIMEOUT);
        assertEquals(new QuestionStatisticsStore.Counts(2, 1, 0, 1), repo.rows(List.of(A)).get(0).counts());
        assertEquals(50, repo.rows(List.of(A)).get(0).counts().accuracy());
    }
}
