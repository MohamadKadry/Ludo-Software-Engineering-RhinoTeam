
package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqliteQuestionRepositoryTest {

    @TempDir
    Path tempDir;

    private final List<String> answers =
            List.of("Answer A", "Answer B",
                    "Answer C", "Answer D");

    private SqliteQuestionRepository repository() {
        return SqliteQuestionRepository.at(
                tempDir.resolve("questions.db"));
    }

    @Test
    void createsDatabaseAndLoadsQuestions() {
        var repo = repository();

        assertTrue(Files.exists(
                tempDir.resolve("questions.db")));

        assertEquals(
                QuestionCatalog.builtIn().size(),
                repo.findAll().size());

        for (Difficulty difficulty : Difficulty.values()) {
            assertTrue(repo.findAll().stream()
                    .filter(q -> q.difficulty() == difficulty)
                    .count() >= 10);
        }
    }

    @Test
    void addsQuestion() {
        var repo = repository();
        int before = repo.findAll().size();

        Question added = repo.add(
                Difficulty.EASY,
                "What is unit testing?",
                answers, 0);

        assertEquals(before + 1, repo.findAll().size());
        assertTrue(repo.findAll().contains(added));
    }

    @Test
    void updatesQuestion() {
        var repo = repository();

        Question added = repo.add(
                Difficulty.EASY,
                "Original question",
                answers, 0);

        Question updated = repo.update(
                added.id(),
                Difficulty.MEDIUM,
                "Updated question",
                answers, 2);

        assertEquals(added.id(), updated.id());
        assertEquals("Updated question", updated.prompt());
        assertEquals(Difficulty.MEDIUM, updated.difficulty());
        assertEquals(2, updated.correctIndex());
        assertTrue(repo.findAll().contains(updated));
    }

    @Test
    void deletesQuestion() {
        var repo = repository();

        Question added = repo.add(
                Difficulty.EASY,
                "Temporary question",
                answers, 0);

        repo.delete(added.id());

        assertFalse(repo.findAll().stream()
                .anyMatch(q -> q.id().equals(added.id())));
    }

    @Test
    void preservesQuestionsAfterReopening() {
        var repo = repository();

        Question added = repo.add(
                Difficulty.HARD,
                "Persistence test",
                answers, 1);

        var reopened = repository();

        assertTrue(reopened.findAll().contains(added));
        assertEquals(repo.findAll(), reopened.findAll());
    }

    @Test
    void rejectsInvalidQuestion() {
        var repo = repository();
        var before = repo.findAll();

        assertThrows(IllegalArgumentException.class,
                () -> repo.add(
                        Difficulty.EASY,
                        "",
                        answers, 0));

        assertEquals(before, repo.findAll());
    }

    @Test
    void preventsDeletingBelowMinimum() {
        var repo = repository();

        while (repo.findAll().stream()
                .filter(q -> q.difficulty() == Difficulty.EASY)
                .count() > 10) {

            Question extra = repo.findAll().stream()
                    .filter(q -> q.difficulty() == Difficulty.EASY)
                    .findFirst().orElseThrow();

            repo.delete(extra.id());
        }

        Question question = repo.findAll().stream()
                .filter(q -> q.difficulty() == Difficulty.EASY)
                .findFirst().orElseThrow();

        assertThrows(IllegalArgumentException.class,
                () -> repo.delete(question.id()));
    }


    @Test
    void storesQuestionsEncrypted() throws Exception {
        var repo = repository();

        String secret = "Confidential question content";

        repo.add(Difficulty.EASY, secret, answers, 0);

        byte[] database = Files.readAllBytes(
                tempDir.resolve("questions.db"));

        String raw = new String(database,
                java.nio.charset.StandardCharsets.ISO_8859_1);

        assertFalse(raw.contains(secret));
    }

    @Test
    void migratesExistingQuestions() {
        Path oldFile = tempDir.resolve("questions.dat");

        var oldRepo = QuestionCatalog.at(oldFile);

        Question added = oldRepo.add(
                Difficulty.HARD,
                "Question from old repository",
                answers, 1);

        var repo = repository();

        assertTrue(repo.findAll().contains(added));
        assertTrue(Files.exists(oldFile));
        assertEquals(oldRepo.findAll(), repo.findAll());
    }

    @Test
    void rejectsTamperedQuestion() throws Exception {
        var repo = repository();

        String id = repo.findAll().get(0).id();

        try (var connection =
                java.sql.DriverManager.getConnection(
                    "jdbc:sqlite:" +
                    tempDir.resolve("questions.db"));

             var statement = connection.prepareStatement(
                 "UPDATE questions SET encrypted_content = ? WHERE id = ?")) {

            statement.setBytes(1, new byte[]{1, 2, 3});
            statement.setString(2, id);
            statement.executeUpdate();
        }

        assertThrows(QuestionDataException.class,
                () -> repository());
    }


    
@Test
void restoresBuiltInQuestions() {
    var repo = repository();

    Question added = repo.add(
            Difficulty.EASY,
            "Temporary restore test",
            answers, 0);

    assertTrue(repo.findAll().contains(added));

    var expected = QuestionCatalog.inMemory(
            QuestionCatalog.builtIn()).findAll();

    repo.restoreBuiltIn();

    assertEquals(expected, repo.findAll());

    assertFalse(repo.findAll().contains(added));

    var reopened = repository();

    assertEquals(expected, reopened.findAll());
}

    @Test
    void rejectsCorruptedDatabaseWithoutOverwriting()
            throws Exception {

        Path file = tempDir.resolve("questions.db");

        byte[] corrupted = {1, 2, 3, 4, 5};

        Files.write(file, corrupted);

        assertThrows(
                QuestionDataException.class,
                () -> SqliteQuestionRepository.at(file));

        assertArrayEquals(
                corrupted,
                Files.readAllBytes(file));
    }
@Test
void providesCorrectSelectionData() {

    var repo = repository();

    var bank = repo.bank();

    var service = new QuestionService(
            bank, new java.util.Random(42));

    for (Difficulty level : Difficulty.values()) {

        var eligible = repo.findAll().stream()
                .filter(q -> q.difficulty() == level)
                .toList();

        assertTrue(eligible.size() >= 10);

        for (int i = 0; i < 30; i++) {

            Question selected = service.select(level);

            assertNotNull(selected);

            assertEquals(level, selected.difficulty());

            assertTrue(eligible.contains(selected));

            assertEquals(4, selected.options().size());

            assertTrue(selected.correctIndex() >= 0
                    && selected.correctIndex() <= 3);
        }
    }
}
@Test
void repeatedInitializationPreservesData() {

    var repo = repository();

    int initialSize = repo.findAll().size();

    Question added = repo.add(
            Difficulty.MEDIUM,
            "Repeated initialization test",
            answers, 1);

    var expected = repo.findAll();

    for (int i = 0; i < 5; i++) {

        var reopened = repository();

        var actual = reopened.findAll();

        assertEquals(initialSize + 1, actual.size());

        assertEquals(expected, actual);

        assertTrue(actual.contains(added));

        long uniqueIds = actual.stream()
                .map(Question::id)
                .distinct()
                .count();

        assertEquals((long) actual.size(), uniqueIds);
    }
}
@Test
void restoresTamperedQuestionData() throws Exception {
    Path db = tempDir.resolve("questions.db");

    SqliteQuestionRepository repo =
            SqliteQuestionRepository.at(db);

    List<Question> expected = repo.findAll();

    try (var connection =
            java.sql.DriverManager.getConnection(
                    "jdbc:sqlite:" + db);
         var statement = connection.prepareStatement(
                 "UPDATE questions SET encrypted_content = ? WHERE id = ?")) {

        statement.setBytes(1, new byte[]{1, 2, 3});
        statement.setString(2, expected.get(0).id());

        assertEquals(1, statement.executeUpdate());
    }

    assertThrows(QuestionDataException.class,
            () -> SqliteQuestionRepository.at(db));

    SqliteQuestionRepository restored =
            SqliteQuestionRepository.restoreBuiltIn(db);

    assertEquals(expected, restored.findAll());

    assertEquals(expected,
            SqliteQuestionRepository.at(db).findAll());
}

}
