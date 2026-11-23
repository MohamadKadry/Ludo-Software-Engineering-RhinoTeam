package View;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Checks display ordering of Hebrew and Arabic names inside English lines, using the JDK's Unicode Bidi algorithm. */
class BidiTest {
    static final String HEBREW = "שאדי מג׳דוב";
    static final String ARABIC = "محمد قادري";

    static java.text.Bidi layout(String line) { return new java.text.Bidi(line, java.text.Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT); }

    @Test void plainRightToLeftNameFlipsTheWholeLineWhichIsTheBugBeingFixed() {
        assertEquals(1, layout(HEBREW + " - 2/4 on route").getBaseLevel(), "documents the current reordering problem");
        assertEquals(1, layout(ARABIC + " - 1/4 on route").getBaseLevel());
    }

    @Test void isolatedHebrewNameKeepsTheEnglishLineLeftToRight() {
        String line = Bidi.isolate(HEBREW) + " - 2/4 on route";
        java.text.Bidi bidi = layout(line);
        assertEquals(0, bidi.getBaseLevel());
        int after = line.indexOf(" - 2/4");
        for (int i = after; i < line.length(); i++) assertEquals(0, bidi.getLevelAt(i) % 2, "LTR at index " + i + " '" + line.charAt(i) + "'");
        assertEquals(1, bidi.getLevelAt(line.indexOf('ש')) % 2, "the name itself stays right-to-left");
    }

    @Test void isolatedArabicNameKeepsPunctuationNumbersAndClockInOrder() {
        String line = "Turn: " + Bidi.isolate(ARABIC) + " (4) — 00:12:05";
        java.text.Bidi bidi = layout(line);
        assertEquals(0, bidi.getBaseLevel());
        for (char c : new char[]{':', '(', '4', ')', '—'}) {
            int i = line.lastIndexOf(c);
            assertEquals(0, bidi.getLevelAt(i) % 2, "'" + c + "' must stay in the left-to-right sentence");
        }
        assertEquals(1, bidi.getLevelAt(line.indexOf('م')) % 2);
    }

    @Test void nameEndingInDigitsOrPunctuationDoesNotLeakIntoFollowingText() {
        String line = Bidi.isolate("שחקן 2!") + " rolled 6.";
        java.text.Bidi bidi = layout(line);
        assertEquals(0, bidi.getBaseLevel());
        int rolled = line.indexOf("rolled");
        assertEquals(0, bidi.getLevelAt(rolled) % 2);
        assertEquals(0, bidi.getLevelAt(line.length() - 1) % 2, "final period stays at the end");
    }

    @Test void isolateWrapsOnceAndHandlesEmptyAndNull() {
        assertEquals("⁨Maya⁩", Bidi.isolate("Maya"));
        assertEquals("", Bidi.isolate(null));
        assertEquals("", Bidi.isolate(""));
        assertTrue(Bidi.isolate("Maya").contains("Maya"), "visible text is unchanged");
    }

    @Test void bidiControlCharactersInsideANameAreRemoved() {
        String spoof = "ab‮cd⁦ef‏";
        assertEquals("⁨abcdef⁩", Bidi.isolate(spoof));
        assertEquals("abcdef", Bidi.stripControls(spoof));
    }

    @Test void scriptDetection() {
        assertTrue(Bidi.startsRightToLeft(HEBREW));
        assertTrue(Bidi.startsRightToLeft("  " + ARABIC));
        assertFalse(Bidi.startsRightToLeft("Maya " + HEBREW));
        assertFalse(Bidi.startsRightToLeft("123"));
        assertFalse(Bidi.startsRightToLeft(null));
        assertTrue(Bidi.containsArabic("Player " + ARABIC));
        assertFalse(Bidi.containsArabic(HEBREW));
        assertFalse(Bidi.containsArabic(null));
    }
}
