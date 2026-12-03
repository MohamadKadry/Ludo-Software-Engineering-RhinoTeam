package Model;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * Encrypts the question bank on disk with AES-256-GCM, so a player who opens the file sees no questions
 * or answers, and any change made outside the game is detected (GCM checks the whole file).
 *
 * <p>File layout: {@code RLQ1} (4 bytes) + a fresh 12-byte nonce per save + the encrypted text and its tag.
 *
 * <p>Limit: the game must read the answers to check them, so the key lives in the program. This stops
 * players from reading or editing the bank; it does not stop someone who takes the program apart.
 */
final class QuestionVault {
    private static final byte[] MAGIC = "RLQ1".getBytes(StandardCharsets.US_ASCII);
    private static final int NONCE = 12, TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec key;

    QuestionVault(byte[] keyMaterial) {
        try { key = new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(keyMaterial), "AES"); }
        catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    /** The game's own key. */
    static QuestionVault standard() {
        return new QuestionVault("Rhino-Ludo/question-bank/v1/7f3c9b1e-2d4a-4e8f-9a61-5c0b8d2e4f17".getBytes(StandardCharsets.UTF_8));
    }

    static boolean looksEncrypted(byte[] data) {
        return data.length > MAGIC.length && Arrays.equals(Arrays.copyOf(data, MAGIC.length), MAGIC);
    }

    byte[] seal(String text) {
        try {
            byte[] nonce = new byte[NONCE];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(MAGIC);
            byte[] body = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[MAGIC.length + NONCE + body.length];
            System.arraycopy(MAGIC, 0, out, 0, MAGIC.length);
            System.arraycopy(nonce, 0, out, MAGIC.length, NONCE);
            System.arraycopy(body, 0, out, MAGIC.length + NONCE, body.length);
            return out;
        } catch (GeneralSecurityException e) { throw new IllegalStateException("The question bank could not be encrypted.", e); }
    }

    /** @throws QuestionDataException when the file is not a question bank or was changed outside the game */
    String open(byte[] data) {
        if (!looksEncrypted(data) || data.length < MAGIC.length + NONCE + TAG_BITS / 8)
            throw new QuestionDataException("The question file is not a Rhino Ludo question bank.");
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, data, MAGIC.length, NONCE));
            cipher.updateAAD(MAGIC);
            return new String(cipher.doFinal(data, MAGIC.length + NONCE, data.length - MAGIC.length - NONCE), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            throw new QuestionDataException("The question file was changed outside the game, so it was not loaded.");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The question bank could not be decrypted.", e);
        }
    }
}
