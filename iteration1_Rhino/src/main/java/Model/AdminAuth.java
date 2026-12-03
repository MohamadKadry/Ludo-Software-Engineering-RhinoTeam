package Model;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Properties;

/**
 * The admin password and login rules for question management.
 *
 * <ul>
 * <li>There is no built-in password: the first admin chooses one (at least 8 characters, with a letter
 *     and a digit).</li>
 * <li>Only a salted PBKDF2-HMAC-SHA256 hash is stored ({@code data/admin.properties}); the password itself
 *     is never written anywhere, and the typed characters are wiped after use.</li>
 * <li>After {@value #MAX_FAILURES} wrong passwords in a row, login is blocked for {@link #LOCKOUT}.</li>
 * <li>A login gives an {@link AdminSession} that ends after {@link AdminSession#IDLE_LIMIT} without activity.</li>
 * </ul>
 */
public final class AdminAuth {
    public static final int MIN_LENGTH = 8, MAX_FAILURES = 5;
    public static final Duration LOCKOUT = Duration.ofSeconds(60);
    static final int ITERATIONS = 210_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Path file;           // null: kept in memory (tests)
    private final Clock clock;
    private final int iterations;
    private byte[] salt, hash;
    private int failures;
    private Instant lockedUntil = Instant.MIN;

    private AdminAuth(Path file, Clock clock, int iterations) {
        this.file = file; this.clock = clock; this.iterations = iterations;
        if (file != null && Files.exists(file)) read();
    }

    public static AdminAuth atDefaultLocation() { return new AdminAuth(DataFolder.file("admin.properties"), Clock.systemUTC(), ITERATIONS); }
    public static AdminAuth at(Path file, Clock clock, int iterations) { return new AdminAuth(file, clock, iterations); }
    public static AdminAuth inMemory(Clock clock) { return new AdminAuth(null, clock, 1_000); }

    /** Whether an admin password has been chosen. */
    public synchronized boolean isSetUp() { return hash != null; }

    /** Explains what is wrong with a new password, or returns null when it is good enough. */
    public static String passwordProblem(char[] password, char[] repeated) {
        if (password == null || password.length < MIN_LENGTH) return "Use at least " + MIN_LENGTH + " characters.";
        boolean letter = false, digit = false;
        for (char c : password) { letter |= Character.isLetter(c); digit |= Character.isDigit(c); }
        if (!letter || !digit) return "Use at least one letter and one digit.";
        if (repeated == null || !Arrays.equals(password, repeated)) return "The two passwords are not the same.";
        return null;
    }

    /** Chooses the admin password (first run only) and logs the admin in. Wipes both arrays. */
    public synchronized AdminSession setUp(char[] password, char[] repeated) {
        try {
            if (isSetUp()) throw new AdminAccessException("An admin password already exists. Log in instead.");
            String problem = passwordProblem(password, repeated);
            if (problem != null) throw new IllegalArgumentException(problem);
            salt = new byte[16];
            RANDOM.nextBytes(salt);
            hash = derive(password, salt, iterations);
            write();
            return new AdminSession(clock);
        } finally { wipe(password); wipe(repeated); }
    }

    /** Logs the admin in, or explains why not. Wipes the array. */
    public synchronized AdminSession login(char[] password) {
        try {
            if (!isSetUp()) throw new AdminAccessException("No admin password has been chosen yet.");
            Instant now = clock.instant();
            if (now.isBefore(lockedUntil)) {
                long seconds = Math.max(1, Duration.between(now, lockedUntil).toSeconds());
                throw new AdminAccessException("Too many wrong passwords. Try again in " + seconds + " seconds.");
            }
            boolean right = password != null && MessageDigest.isEqual(derive(password, salt, iterations), hash);
            if (right) { failures = 0; return new AdminSession(clock); }
            failures++;
            if (failures >= MAX_FAILURES) {
                failures = 0;
                lockedUntil = now.plus(LOCKOUT);
                throw new AdminAccessException("Too many wrong passwords. Login is blocked for " + LOCKOUT.toSeconds() + " seconds.");
            }
            int left = MAX_FAILURES - failures;
            throw new AdminAccessException("Wrong password. " + left + (left == 1 ? " try" : " tries") + " left before login is blocked.");
        } finally { wipe(password); }
    }

    static byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
        finally { spec.clearPassword(); }
    }

    private static void wipe(char[] chars) { if (chars != null) Arrays.fill(chars, '\0'); }

    private void read() {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { p.load(in); }
        catch (IOException e) { throw new UncheckedIOException("The admin settings could not be read: " + file, e); }
        try {
            salt = Base64.getDecoder().decode(p.getProperty("salt"));
            hash = Base64.getDecoder().decode(p.getProperty("hash"));
        } catch (RuntimeException e) {
            throw new AdminAccessException("The admin settings file is damaged. Ask the team to reset it.");
        }
    }

    private void write() {
        if (file == null) return;
        Properties p = new Properties();
        p.setProperty("algorithm", "PBKDF2WithHmacSHA256");
        p.setProperty("iterations", String.valueOf(iterations));
        p.setProperty("salt", Base64.getEncoder().encodeToString(salt));
        p.setProperty("hash", Base64.getEncoder().encodeToString(hash));
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                p.store(out, "Rhino Ludo admin password (salted hash only; the password is not stored)");
            }
        } catch (IOException e) { throw new UncheckedIOException("The admin password could not be saved: " + file, e); }
    }
}
