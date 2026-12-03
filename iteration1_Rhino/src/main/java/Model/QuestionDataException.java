package Model;

/** The question file is missing parts, is not a question bank, or was changed outside the game. */
public final class QuestionDataException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public QuestionDataException(String message) { super(message); }
}
