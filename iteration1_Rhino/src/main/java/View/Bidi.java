package View;

/**
 * Bidirectional-text helpers for player names shown inside English UI text.
 *
 * <p>A Hebrew or Arabic name at the start of a line makes Swing treat the whole line as
 * right-to-left, so "שאדי - 2/4 on route" is displayed reordered. Wrapping each name in
 * Unicode directional isolates (FSI ... PDI, Unicode Bidirectional Algorithm X5c/X6a)
 * keeps the name's own direction while the surrounding text, numbers and punctuation keep
 * the line's direction.
 *
 * <p>UI-only utility: it never changes the stored player name. Not used by any screen yet.
 */
public final class Bidi {
    /** FIRST STRONG ISOLATE: the isolated text takes the direction of its first strong letter. */
    public static final char FSI = '⁨';
    /** POP DIRECTIONAL ISOLATE: ends the isolate opened by {@link #FSI}. */
    public static final char PDI = '⁩';

    private Bidi() { }

    /**
     * Returns the text ready to be placed inside a left-to-right UI line, for display only.
     * Bidirectional control characters already inside the text are removed first, so a name
     * cannot reorder or hide the text that follows it. {@code null} becomes "".
     *
     * <p>Only text containing right-to-left letters (Hebrew, Arabic) is wrapped in an isolate.
     * Left-to-right text cannot reorder an English line, and Java draws the isolate characters
     * as visible boxes when a line contains no right-to-left text, so it is returned unwrapped.
     */
    public static String isolate(String text) {
        if (text == null) return "";
        String clean = stripControls(text);
        return containsRightToLeft(clean) ? FSI + clean + PDI : clean;
    }

    /** True when the text contains at least one strong right-to-left character (Hebrew, Arabic and other RTL scripts). */
    public static boolean containsRightToLeft(String text) {
        if (text == null) return false;
        return text.codePoints().anyMatch(cp -> {
            byte d = Character.getDirectionality(cp);
            return d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC;
        });
    }

    /** Removes the explicit bidirectional formatting characters U+200E, U+200F, U+202A-U+202E and U+2066-U+2069. */
    public static String stripControls(String text) {
        if (text == null) return "";
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean control = c == '‎' || c == '‏'
                || (c >= '‪' && c <= '‮') || (c >= '⁦' && c <= '⁩');
            if (!control) out.append(c);
        }
        return out.toString();
    }

    /** True when the first strong (letter) character of the text is right-to-left, such as Hebrew or Arabic. */
    public static boolean startsRightToLeft(String text) {
        if (text == null) return false;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            byte d = Character.getDirectionality(cp);
            if (d == Character.DIRECTIONALITY_LEFT_TO_RIGHT) return false;
            if (d == Character.DIRECTIONALITY_RIGHT_TO_LEFT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) return true;
            i += Character.charCount(cp);
        }
        return false;
    }

    /** True when the text contains at least one Arabic-script character. */
    public static boolean containsArabic(String text) {
        if (text == null) return false;
        return text.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.ARABIC);
    }
}
