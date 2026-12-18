package Model;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Admin password, lockout, sessions, the encrypted question bank and the protection proxy. */
class AdminSecurityTest {
    /** Size of the built-in bank, so the test keeps working when questions are added to it. */
    static final int N = QuestionCatalog.builtIn().size();
    static final String NEXT = String.valueOf(N + 1);
    @TempDir Path dir;

    /** A clock the test can move forward. */
    static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-03T12:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
    static char[] pw(String s) { return s.toCharArray(); }
    static final List<String> ANSWERS = List.of("Strategy", "Observer", "Factory Method", "Template Method");

    // ------------------------------------------------------------------ password and login

    @Test void weakOrMismatchedPasswordsAreRefused() {
        assertNotNull(AdminAuth.passwordProblem(pw("short1"), pw("short1")));
        assertNotNull(AdminAuth.passwordProblem(pw("onlyletters"), pw("onlyletters")));
        assertNotNull(AdminAuth.passwordProblem(pw("12345678"), pw("12345678")));
        assertNotNull(AdminAuth.passwordProblem(pw("rhino2026"), pw("rhino2027")));
        assertNull(AdminAuth.passwordProblem(pw("rhino2026"), pw("rhino2026")));
        AdminAuth auth = AdminAuth.inMemory(new TestClock());
        assertThrows(IllegalArgumentException.class, () -> auth.setUp(pw("abc"), pw("abc")));
        assertFalse(auth.isSetUp());
    }
    @Test void onlyASaltedHashIsStoredAndTheTypedCharactersAreWiped() throws Exception {
        Path file = dir.resolve("admin.properties");
        AdminAuth auth = AdminAuth.at(file, new TestClock(), 1_000);
        char[] typed = pw("rhino2026"), again = pw("rhino2026");
        assertTrue(auth.setUp(typed, again).isActive());
        assertArrayEquals(new char[9], typed);
        assertArrayEquals(new char[9], again);
        String saved = Files.readString(file, StandardCharsets.UTF_8);
        assertFalse(saved.contains("rhino2026"));
        assertTrue(saved.contains("salt=") && saved.contains("hash=") && saved.contains("PBKDF2WithHmacSHA256"));
        AdminAuth reopened = AdminAuth.at(file, new TestClock(), 1_000);
        assertTrue(reopened.isSetUp());
        assertTrue(reopened.login(pw("rhino2026")).isActive());
        assertThrows(AdminAccessException.class, () -> reopened.setUp(pw("other2026"), pw("other2026")));
    }
    @Test void twoAdminsWithTheSamePasswordGetDifferentHashes() throws Exception {
        AdminAuth.at(dir.resolve("a"), new TestClock(), 1_000).setUp(pw("rhino2026"), pw("rhino2026"));
        AdminAuth.at(dir.resolve("b"), new TestClock(), 1_000).setUp(pw("rhino2026"), pw("rhino2026"));
        assertNotEquals(Files.readAllLines(dir.resolve("a")).stream().filter(l -> l.startsWith("hash=")).findFirst(),
            Files.readAllLines(dir.resolve("b")).stream().filter(l -> l.startsWith("hash=")).findFirst());
    }
    @Test void fiveWrongPasswordsBlockLoginForAMinute() {
        TestClock clock = new TestClock();
        AdminAuth auth = AdminAuth.inMemory(clock);
        auth.setUp(pw("rhino2026"), pw("rhino2026"));
        for (int i = 1; i <= 4; i++) {
            AdminAccessException e = assertThrows(AdminAccessException.class, () -> auth.login(pw("guess")));
            assertTrue(e.getMessage().contains((5 - i) + " tr"), e.getMessage());
        }
        assertTrue(assertThrows(AdminAccessException.class, () -> auth.login(pw("guess"))).getMessage().contains("blocked"));
        // even the right password waits until the block ends
        assertTrue(assertThrows(AdminAccessException.class, () -> auth.login(pw("rhino2026"))).getMessage().contains("Try again"));
        clock.advance(AdminAuth.LOCKOUT);
        assertTrue(auth.login(pw("rhino2026")).isActive());
    }
    @Test void aSessionEndsOnLogoutOrAfterFiveIdleMinutes() {
        TestClock clock = new TestClock();
        AdminAuth auth = AdminAuth.inMemory(clock);
        AdminSession s = auth.setUp(pw("rhino2026"), pw("rhino2026"));
        clock.advance(Duration.ofMinutes(4)); s.touch();
        clock.advance(Duration.ofMinutes(4));
        assertTrue(s.isActive(), "activity keeps the session open");
        clock.advance(Duration.ofMinutes(1));
        assertFalse(s.isActive(), "five minutes without activity end it");
        s.touch();
        assertFalse(s.isActive(), "an ended session cannot be revived");
        AdminSession other = auth.login(pw("rhino2026"));
        other.logout();
        assertFalse(other.isActive());
    }

    // ------------------------------------------------------------------ encrypted question bank

    @Test void theFirstRunWritesTheBuiltInQuestionsEncrypted() throws Exception {
        Path file = dir.resolve("data").resolve("questions.dat");
        QuestionCatalog bank = QuestionCatalog.at(file);
        assertEquals(N, bank.findAll().size());
        byte[] raw = Files.readAllBytes(file);
        assertEquals("RLQ1", new String(raw, 0, 4, StandardCharsets.US_ASCII));
        String asText = new String(raw, StandardCharsets.ISO_8859_1);
        for (Question q : bank.findAll()) {
            assertFalse(asText.contains(q.prompt()), "question text must not be readable in the file");
            assertFalse(asText.contains(q.options().get(q.correctIndex())) && q.options().get(q.correctIndex()).length() > 6, "answers must not be readable");
        }
        assertEquals(bank.findAll(), QuestionCatalog.at(file).findAll());
    }
    @Test void changesAreSavedAndSurviveARestart() {
        Path file = dir.resolve("questions.dat");
        QuestionCatalog bank = QuestionCatalog.at(file);
        Question added = bank.add(Difficulty.HARD, "  Which pattern wraps an object to control access?  ", List.of("Proxy", "Adapter", "Facade", "Bridge"), 0);
        assertEquals(NEXT, added.id());
        assertEquals("Which pattern wraps an object to control access?", added.prompt());
        bank.update("1", Difficulty.EASY, "מי מציג את לוח המשחק?", List.of("View", "Model", "Controller", "Repository"), 0);
        bank.delete(NEXT);
        QuestionCatalog again = QuestionCatalog.at(file);
        assertEquals(N, again.findAll().size());
        assertEquals("מי מציג את לוח המשחק?", again.findAll().stream().filter(q -> q.id().equals("1")).findFirst().orElseThrow().prompt());
        assertEquals(NEXT, again.add(Difficulty.EASY, "Next?", ANSWERS, 1).id());
    }
    @Test void questionsAreCheckedBeforeSaving() {
        QuestionCatalog bank = QuestionCatalog.inMemory(QuestionCatalog.builtIn());
        assertThrows(IllegalArgumentException.class, () -> bank.add(Difficulty.EASY, "  ", ANSWERS, 0));
        assertThrows(IllegalArgumentException.class, () -> bank.add(Difficulty.EASY, "Q?", List.of("a", "b", "c", "a"), 0));
        assertThrows(IllegalArgumentException.class, () -> bank.add(Difficulty.EASY, "Q?", List.of("a", "b", "c", " "), 0));
        assertThrows(IllegalArgumentException.class, () -> bank.add(Difficulty.EASY, "Q?", ANSWERS, 4));
        assertThrows(IllegalArgumentException.class, () -> bank.add(Difficulty.EASY, "Q\tQ", ANSWERS, 0));
        assertThrows(IllegalArgumentException.class, () -> bank.add(null, "Q?", ANSWERS, 0));
        assertThrows(IllegalArgumentException.class, () -> bank.add(Difficulty.EASY, "x".repeat(QuestionCatalog.MAX_PROMPT + 1), ANSWERS, 0));
        assertThrows(IllegalArgumentException.class, () -> bank.update("999", Difficulty.EASY, "Q?", ANSWERS, 0));
        assertEquals("Answer 4 is the same as another answer.", QuestionCatalog.problem("Q?", List.of("a", "b", "c", "A"), 0));
        assertEquals(N, bank.findAll().size());
    }
    @Test void eachLevelKeepsAtLeastTenQuestions() {
        QuestionCatalog bank = QuestionCatalog.inMemory(QuestionCatalog.builtIn());
        // bring Easy down to the minimum, whatever the size of the built-in bank
        List<String> easy = bank.findAll().stream().filter(q -> q.difficulty() == Difficulty.EASY).map(Question::id).toList();
        for (int i = 0; i < easy.size() - QuestionCatalog.MINIMUM_PER_LEVEL; i++) bank.delete(easy.get(i));
        String last = easy.get(easy.size() - 1);
        int left = bank.findAll().size();
        assertTrue(assertThrows(IllegalArgumentException.class, () -> bank.delete(last)).getMessage().contains("at least 10"));
        assertThrows(IllegalArgumentException.class, () -> bank.update(last, Difficulty.HARD, "Q?", ANSWERS, 0));
        Question extra = bank.add(Difficulty.EASY, "Extra?", ANSWERS, 2);
        bank.delete(last);   // now Easy has 10 left again
        assertEquals(left, bank.findAll().size());
        assertTrue(bank.findAll().contains(extra));
    }
    @Test void aFileChangedOutsideTheGameIsDetectedAndCanBeRestored() throws Exception {
        Path file = dir.resolve("questions.dat");
        QuestionCatalog.at(file).add(Difficulty.MEDIUM, "Kept?", ANSWERS, 0);
        byte[] raw = Files.readAllBytes(file);
        raw[raw.length / 2] ^= 1;
        Files.write(file, raw);
        assertTrue(assertThrows(QuestionDataException.class, () -> QuestionCatalog.at(file)).getMessage().contains("changed outside"));
        Files.writeString(file, "1\tEASY\tplain text?\ta\tb\tc\td\t0\n");
        assertThrows(QuestionDataException.class, () -> QuestionCatalog.at(file));
        assertEquals(N, QuestionCatalog.restoreBuiltIn(file).findAll().size());
        assertEquals(N, QuestionCatalog.at(file).findAll().size());
    }

    // ------------------------------------------------------------------ protection proxy

    @Test void theProxyRefusesEverythingWithoutAnActiveAdminSession() throws Exception {
        TestClock clock = new TestClock();
        AdminAuth auth = AdminAuth.inMemory(clock);
        AdminSession[] current = {null};
        QuestionCatalog real = QuestionCatalog.inMemory(QuestionCatalog.builtIn());
        Path log = dir.resolve("admin-log.csv");
        QuestionRepository guarded = new SecuredQuestionRepository(real, () -> current[0], log);

        assertThrows(AdminAccessException.class, guarded::findAll);
        assertThrows(AdminAccessException.class, () -> guarded.add(Difficulty.EASY, "Q?", ANSWERS, 0));
        assertThrows(AdminAccessException.class, () -> guarded.delete("1"));
        assertEquals(N, real.findAll().size(), "nothing changed");

        current[0] = auth.setUp(pw("rhino2026"), pw("rhino2026"));
        assertEquals(N, guarded.findAll().size());
        Question q = guarded.add(Difficulty.EASY, "Q?", ANSWERS, 0);
        guarded.update(q.id(), Difficulty.EASY, "Q2?", ANSWERS, 1);
        guarded.delete(q.id());
        List<String> lines = Files.readAllLines(log);
        assertEquals("timestamp,action,question_id", lines.get(0));
        assertTrue(lines.get(1).endsWith(",add," + NEXT) && lines.get(2).endsWith(",edit," + NEXT) && lines.get(3).endsWith(",delete," + NEXT), lines.toString());

        clock.advance(AdminSession.IDLE_LIMIT);
        assertThrows(AdminAccessException.class, guarded::findAll, "an idle session is refused");
        current[0] = auth.login(pw("rhino2026"));
        current[0].logout();
        assertThrows(AdminAccessException.class, () -> guarded.add(Difficulty.EASY, "Q?", ANSWERS, 0));
    }
}
