package Model;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Iteration 3, T85 (Shadi): what every question store must do so the game and the admin screen work the same
 * whatever is behind them. The controller only talks to {@link QuestionRepository}, so a database repository
 * plugs in by passing these tests:
 * <pre>
 *   class SqliteQuestionRepositoryTest extends QuestionRepositoryContract {
 *       protected QuestionRepository fresh()  { ... new database file seeded with the built-in questions ... }
 *       protected QuestionRepository reopen() { ... open the SAME database file again (a game restart) ... }
 *   }
 * </pre>
 */
abstract class QuestionRepositoryContract {

    /** A new store holding exactly the built-in questions. */
    protected abstract QuestionRepository fresh();

    /** The store from the last {@link #fresh()} call opened again, as after closing and restarting the game. */
    protected abstract QuestionRepository reopen();

    static final List<String> FOUR = List.of("Alpha", "Beta", "Gamma", "Delta");

    @Test void startsWithTheBuiltInQuestions() {
        assertEquals(QuestionCatalog.builtIn().size(), fresh().findAll().size());
    }

    @Test void everyLevelHasEnoughQuestionsToPlay() {
        List<Question> all = fresh().findAll();
        for (Difficulty d : Difficulty.values())
            assertTrue(all.stream().filter(q -> q.difficulty() == d).count() >= QuestionCatalog.MINIMUM_PER_LEVEL, d.name());
    }

    @Test void addedQuestionGetsANewIdAndIsListed() {
        QuestionRepository repo = fresh();
        Question q = repo.add(Difficulty.HARD, "Contract question?", FOUR, 2);
        assertTrue(repo.findAll().stream().noneMatch(o -> o != q && o.id().equals(q.id()) && !o.equals(q)));
        assertTrue(repo.findAll().contains(q));
        assertEquals(2, q.correctIndex());
    }

    @Test void updateChangesTheTextAndKeepsTheId() {
        QuestionRepository repo = fresh();
        Question q = repo.add(Difficulty.EASY, "Before?", FOUR, 0);
        Question changed = repo.update(q.id(), Difficulty.EASY, "After?", FOUR, 3);
        assertEquals(q.id(), changed.id());
        assertEquals("After?", repo.findAll().stream().filter(o -> o.id().equals(q.id())).findFirst().orElseThrow().prompt());
    }

    @Test void deleteRemovesTheQuestion() {
        QuestionRepository repo = fresh();
        Question q = repo.add(Difficulty.MEDIUM, "Remove me?", FOUR, 1);
        repo.delete(q.id());
        assertTrue(repo.findAll().stream().noneMatch(o -> o.id().equals(q.id())));
    }

    @Test void aLevelCannotDropBelowTheMinimum() {
        QuestionRepository repo = fresh();
        List<Question> easy = repo.findAll().stream().filter(q -> q.difficulty() == Difficulty.EASY).toList();
        for (int i = 0; i < easy.size() - QuestionCatalog.MINIMUM_PER_LEVEL; i++) repo.delete(easy.get(i).id());
        String last = easy.get(easy.size() - 1).id();
        assertThrows(IllegalArgumentException.class, () -> repo.delete(last));
    }

    @Test void invalidQuestionsAreRefused() {
        QuestionRepository repo = fresh();
        int before = repo.findAll().size();
        assertThrows(IllegalArgumentException.class, () -> repo.add(Difficulty.EASY, " ", FOUR, 0));
        assertThrows(IllegalArgumentException.class, () -> repo.add(Difficulty.EASY, "Q?", List.of("a", "b"), 0));
        assertThrows(IllegalArgumentException.class, () -> repo.add(Difficulty.EASY, "Q?", FOUR, 4));
        assertEquals(before, repo.findAll().size(), "nothing was saved");
    }

    @Test void changesSurviveARestart() {
        QuestionRepository repo = fresh();
        Question added = repo.add(Difficulty.HARD, "Still here after a restart?", FOUR, 1);
        Question edited = repo.update(repo.findAll().get(0).id(), repo.findAll().get(0).difficulty(), "Edited before restart?", FOUR, 0);
        List<Question> after = reopen().findAll();
        assertTrue(after.contains(added));
        assertTrue(after.contains(edited));
    }

    @Test void theGameDrawsFromTheStore() {
        QuestionRepository repo = fresh();
        Question q = repo.add(Difficulty.HARD, "Only in this store?", FOUR, 1);
        QuestionBank bank = new QuestionBank(reopen().findAll());
        assertTrue(bank.questions().contains(q), "an admin edit reaches gameplay");
    }
}
