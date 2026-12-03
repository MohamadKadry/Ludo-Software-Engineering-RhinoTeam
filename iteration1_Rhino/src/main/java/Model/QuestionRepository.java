package Model;

import java.util.List;

/**
 * The question bank as the rest of the game sees it: read, add, change and remove questions.
 * Implemented by {@link QuestionCatalog} (the real bank) and by {@link SecuredQuestionRepository},
 * a protection proxy that lets only a logged-in admin through.
 */
public interface QuestionRepository {
    /** All questions, ordered by level and then by number. */
    List<Question> findAll();
    /** Adds a question; the bank gives it the next free number. Returns it as saved. */
    Question add(Difficulty difficulty, String prompt, List<String> answers, int correctIndex);
    /** Changes the question with this number. Returns it as saved. */
    Question update(String id, Difficulty difficulty, String prompt, List<String> answers, int correctIndex);
    /** Removes a question. A level must keep at least {@value QuestionCatalog#MINIMUM_PER_LEVEL} questions. */
    void delete(String id);
}
