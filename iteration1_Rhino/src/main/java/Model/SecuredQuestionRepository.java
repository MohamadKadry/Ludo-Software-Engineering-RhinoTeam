package Model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Protection Proxy (GoF) for the question bank. It has the same interface as the real bank, but every
 * call — reading the answers included — first checks that an admin is logged in and the session is
 * still active. Otherwise it refuses with {@link AdminAccessException}, whatever screen or code called it.
 * Each change is also written to the admin log ({@code data/admin-log.csv}): when, what, which question.
 */
public final class SecuredQuestionRepository implements QuestionRepository {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy;HH:mm:ss");
    private final QuestionRepository real;
    private final Supplier<AdminSession> session;
    private final Path log;            // null: no log

    public SecuredQuestionRepository(QuestionRepository real, Supplier<AdminSession> session, Path log) {
        this.real = Objects.requireNonNull(real); this.session = Objects.requireNonNull(session); this.log = log;
    }

    private void allow() {
        AdminSession s = session.get();
        if (s == null || !s.isActive()) throw new AdminAccessException("Only a logged-in admin can see or change the questions. Please log in again.");
        s.touch();
    }

    @Override public List<Question> findAll() { allow(); return real.findAll(); }

    @Override public Question add(Difficulty difficulty, String prompt, List<String> answers, int correctIndex) {
        allow();
        Question q = real.add(difficulty, prompt, answers, correctIndex);
        record("add", q.id());
        return q;
    }

    @Override public Question update(String id, Difficulty difficulty, String prompt, List<String> answers, int correctIndex) {
        allow();
        Question q = real.update(id, difficulty, prompt, answers, correctIndex);
        record("edit", id);
        return q;
    }

    @Override public void delete(String id) {
        allow();
        real.delete(id);
        record("delete", id);
    }

    private void record(String action, String id) {
        if (log == null) return;
        try {
            if (log.getParent() != null) Files.createDirectories(log.getParent());
            boolean fresh = !Files.exists(log);
            String line = (fresh ? "timestamp,action,question_id\r\n" : "") + WHEN.format(LocalDateTime.now()) + "," + action + "," + id + "\r\n";
            Files.writeString(log, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) { /* the change is saved; a missing log line must not undo it */ }
    }
}
