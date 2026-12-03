package Model;

/** Thrown when someone who is not a logged-in admin tries to see or change the question bank, or a login fails. */
public final class AdminAccessException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public AdminAccessException(String message) { super(message); }
}
