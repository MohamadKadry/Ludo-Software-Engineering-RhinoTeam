package Model;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The real question bank. Keeps the questions in memory, checks every change, and (when it has a file)
 * saves the whole bank encrypted after each change. The first time there is no file, it starts from the
 * questions that ship with the game.
 *
 * <p>Rules for every question: a prompt and four different answers, none empty, no tabs or line breaks,
 * at most {@value #MAX_PROMPT} / {@value #MAX_ANSWER} characters; each level keeps at least
 * {@value #MINIMUM_PER_LEVEL} questions (the board needs them).
 */
public final class QuestionCatalog implements QuestionRepository {
    public static final int MINIMUM_PER_LEVEL = 10, MAX_PROMPT = 300, MAX_ANSWER = 120;
    private final List<Question> questions = new ArrayList<>();
    private final Path file;           // null: in memory only
    private final QuestionVault vault;

    private QuestionCatalog(List<Question> start, Path file, QuestionVault vault) {
        this.file = file; this.vault = vault;
        new QuestionBank(start);       // same checks as the game: unique numbers, ten per level
        questions.addAll(start);
        sort();
    }

    /** A bank that lives only while the program runs (tests). */
    public static QuestionCatalog inMemory(List<Question> questions) { return new QuestionCatalog(questions, null, null); }

    /** The game's bank at {@code data/questions.dat} next to the game. */
    public static QuestionCatalog atDefaultLocation() { return at(DataFolder.file("questions.dat")); }

    /**
     * The bank kept encrypted in {@code file}. When the file does not exist yet, starts from the built-in
     * questions and writes them.
     * @throws QuestionDataException when the file exists but was changed outside the game or is not a bank
     */
    public static QuestionCatalog at(Path file) {
        QuestionVault vault = QuestionVault.standard();
        try {
            if (!Files.exists(file)) {
                QuestionCatalog fresh = new QuestionCatalog(builtIn(), file.toAbsolutePath(), vault);
                fresh.save();
                return fresh;
            }
            String text = vault.open(Files.readAllBytes(file));
            List<Question> loaded;
            try { loaded = QuestionBank.load(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8))).questions(); }
            catch (IllegalArgumentException bad) { throw new QuestionDataException("The question file is damaged: " + bad.getMessage()); }
            return new QuestionCatalog(loaded, file.toAbsolutePath(), vault);
        } catch (IOException e) {
            throw new UncheckedIOException("The question bank could not be read: " + file, e);
        }
    }

    /** The questions that ship with the game. */
    public static List<Question> builtIn() {
        try { return QuestionBank.loadDefault().questions(); }
        catch (IOException e) { throw new UncheckedIOException("The built-in questions are missing.", e); }
    }

    /** Replaces a damaged file with the built-in questions. */
    public static QuestionCatalog restoreBuiltIn(Path file) {
        try { Files.deleteIfExists(file); } catch (IOException e) { throw new UncheckedIOException(e); }
        return at(file);
    }

    public Optional<Path> location() { return Optional.ofNullable(file); }

    /** The bank in the form the game uses to pick questions. */
    public QuestionBank bank() { return new QuestionBank(questions); }

    @Override public synchronized List<Question> findAll() { return List.copyOf(questions); }

    @Override public synchronized Question add(Difficulty difficulty, String prompt, List<String> answers, int correctIndex) {
        int next = questions.stream().mapToInt(q -> number(q.id())).max().orElse(0) + 1;
        reject(problem(prompt, answers, correctIndex));
        if (difficulty == null) throw new IllegalArgumentException("Choose a level.");
        Question q = new Question(String.valueOf(next), difficulty, clean(prompt), cleanAll(answers), correctIndex);
        questions.add(q);
        sort(); save();
        return q;
    }

    @Override public synchronized Question update(String id, Difficulty difficulty, String prompt, List<String> answers, int correctIndex) {
        reject(problem(prompt, answers, correctIndex));
        if (difficulty == null) throw new IllegalArgumentException("Choose a level.");
        Question q = new Question(id, difficulty, clean(prompt), cleanAll(answers), correctIndex);
        int at = indexOf(q.id());
        Question before = questions.get(at);
        if (before.difficulty() != q.difficulty() && count(before.difficulty()) <= MINIMUM_PER_LEVEL)
            throw new IllegalArgumentException(levelName(before.difficulty()) + " needs at least " + MINIMUM_PER_LEVEL
                + " questions, so this one cannot move to another level.");
        questions.set(at, q);
        sort(); save();
        return q;
    }

    @Override public synchronized void delete(String id) {
        int at = indexOf(id);
        Difficulty level = questions.get(at).difficulty();
        if (count(level) <= MINIMUM_PER_LEVEL)
            throw new IllegalArgumentException(levelName(level) + " needs at least " + MINIMUM_PER_LEVEL + " questions, so none can be deleted. Add one first.");
        questions.remove(at);
        save();
    }

    // ------------------------------------------------------------------ rules

    private static String clean(String text) {
        if (text == null) throw new IllegalArgumentException("Write the question.");
        return text.strip();
    }

    private static List<String> cleanAll(List<String> answers) {
        if (answers == null || answers.size() != 4) throw new IllegalArgumentException("A question needs four answers.");
        return answers.stream().map(a -> a == null ? "" : a.strip()).toList();
    }

    private static void reject(String problem) { if (problem != null) throw new IllegalArgumentException(problem); }

    /** Explains the first problem with a question, or returns null when it can be saved. */
    public static String problem(String prompt, List<String> answers, int correctIndex) {
        String p = prompt == null ? "" : prompt.strip();
        if (p.isEmpty()) return "Write the question.";
        if (p.length() > MAX_PROMPT) return "The question is too long (at most " + MAX_PROMPT + " characters).";
        if (p.contains("\t") || p.contains("\n") || p.contains("\r")) return "The question must be on one line.";
        if (answers == null || answers.size() != 4) return "A question needs four answers.";
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            String a = answers.get(i) == null ? "" : answers.get(i).strip();
            if (a.isEmpty()) return "Answer " + (i + 1) + " is empty.";
            if (a.length() > MAX_ANSWER) return "Answer " + (i + 1) + " is too long (at most " + MAX_ANSWER + " characters).";
            if (a.contains("\t") || a.contains("\n") || a.contains("\r")) return "Answer " + (i + 1) + " must be on one line.";
            if (!seen.add(a.toLowerCase(Locale.ROOT))) return "Answer " + (i + 1) + " is the same as another answer.";
        }
        if (correctIndex < 0 || correctIndex > 3) return "Choose the correct answer.";
        return null;
    }

    private void sort() {
        questions.sort(Comparator.comparing(Question::difficulty).thenComparingInt(q -> number(q.id())));
    }

    private int indexOf(String id) {
        for (int i = 0; i < questions.size(); i++) if (questions.get(i).id().equals(id)) return i;
        throw new IllegalArgumentException("There is no question " + id + ".");
    }

    private long count(Difficulty level) { return questions.stream().filter(q -> q.difficulty() == level).count(); }

    private static String levelName(Difficulty d) { return d.toString(); }

    private static int number(String id) {
        try { return Integer.parseInt(id.trim()); } catch (NumberFormatException e) { return 0; }
    }

    private void save() {
        if (file == null) return;
        StringBuilder tsv = new StringBuilder();
        for (Question q : questions) {
            tsv.append(q.id()).append('\t').append(q.difficulty().name()).append('\t').append(q.prompt());
            for (String a : q.options()) tsv.append('\t').append(a);
            tsv.append('\t').append(q.correctIndex()).append('\n');
        }
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temp, vault.seal(tsv.toString()));
            try { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) {
            throw new UncheckedIOException("The question bank could not be saved: " + file, e);
        }
    }
}
