package View;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

/** Checks display ordering of names inside English lines, using the JDK's Unicode Bidi algorithm. */
class BidiTest {
    static final String HEBREW = "שאדי מג׳דוב";
    static final String ARABIC = "محمد قادري";
    static final String FSI = "⁨", PDI = "⁩";

    static java.text.Bidi layout(String line) { return new java.text.Bidi(line, java.text.Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT); }
    static boolean ltr(java.text.Bidi bidi, int index) { return bidi.getLevelAt(index) % 2 == 0; }

    /** Asserts the line is laid out left to right and every character from {@code from} to the end stays left to right. */
    static void assertEnglishTailInOrder(String line, int from) {
        java.text.Bidi bidi = layout(line);
        assertEquals(0, bidi.getBaseLevel(), "line base direction must be left to right: " + line);
        for (int i = from; i < line.length(); i++) assertTrue(ltr(bidi, i), "LTR at index " + i + " '" + line.charAt(i) + "'");
    }

    // ---- the problem being fixed ---------------------------------------------------------

    @Test void plainRightToLeftNameFlipsTheWholeLineWhichIsTheBugBeingFixed() {
        assertEquals(1, layout(HEBREW + " - 2/4 on route").getBaseLevel(), "documents the reordering problem");
        assertEquals(1, layout(ARABIC + " - 1/4 on route").getBaseLevel());
    }

    // ---- English-only names: no invisible markers -----------------------------------------

    @ParameterizedTest @ValueSource(strings = {"Maya", "Worod", "Player 4", "O'Brien-Smith", "A.J. (2)", "123", "!!"})
    void englishOnlyAndNeutralNamesGetNoMarkers(String name) {
        String shown = Bidi.isolate(name);
        assertEquals(name, shown);
        assertFalse(shown.contains(FSI) || shown.contains(PDI));
        assertEnglishTailInOrder(shown + " - 0/4 on route", 0);
    }

    // ---- Hebrew names --------------------------------------------------------------------

    @Test void hebrewNameIsIsolatedAndKeepsTheEnglishLineInOrder() {
        assertEquals(FSI + HEBREW + PDI, Bidi.isolate(HEBREW));
        String line = Bidi.isolate(HEBREW) + " - 2/4 on route";
        assertEnglishTailInOrder(line, line.indexOf(" - 2/4"));
        assertFalse(ltr(layout(line), line.indexOf('ש')), "the name itself stays right to left");
    }

    // ---- Arabic names --------------------------------------------------------------------

    @Test void arabicNameIsIsolatedAndKeepsPunctuationNumbersAndClockInOrder() {
        assertEquals(FSI + ARABIC + PDI, Bidi.isolate(ARABIC));
        String line = "Turn: " + Bidi.isolate(ARABIC) + " (4) — 00:12:05";
        java.text.Bidi bidi = layout(line);
        assertEquals(0, bidi.getBaseLevel());
        for (char c : new char[]{':', '(', '4', ')', '—'}) assertTrue(ltr(bidi, line.lastIndexOf(c)), "'" + c + "' stays in the English sentence");
        assertFalse(ltr(bidi, line.indexOf('م')));
    }

    // ---- mixed names ---------------------------------------------------------------------

    @Test void englishFirstMixedNameIsIsolatedAndKeepsItsOwnOrder() {
        String line = Bidi.isolate("Maya שרה") + " - 1/4 on route";
        assertTrue(line.startsWith(FSI) && line.contains(PDI));
        java.text.Bidi bidi = layout(line);
        assertTrue(ltr(bidi, line.indexOf('M')), "first strong letter is English, so the name reads left to right");
        assertFalse(ltr(bidi, line.indexOf('ש')), "its Hebrew part is still right to left");
        assertEnglishTailInOrder(line, line.indexOf(" - 1/4"));
    }

    @Test void arabicFirstMixedNameIsIsolatedAndKeepsTheLineInOrder() {
        String line = "Turn: " + Bidi.isolate("محمد Ali") + " rolled 6.";
        assertTrue(line.contains(FSI) && line.contains(PDI));
        assertEnglishTailInOrder(line, line.indexOf(" rolled"));
        assertEnglishTailInOrder(line.substring(0, line.indexOf(FSI)), 0);
    }

    // ---- numbers and punctuation ---------------------------------------------------------

    @Test void hebrewNameEndingInDigitsAndPunctuationDoesNotLeak() {
        String line = Bidi.isolate("שחקן 2!") + " rolled 6.";
        assertEnglishTailInOrder(line, line.indexOf(" rolled"));
        assertFalse(ltr(layout(line), line.indexOf('!')), "the name's own '!' stays inside the right-to-left name");
    }

    @Test void arabicNameWithArabicIndicDigitsDoesNotLeak() {
        String line = Bidi.isolate("لاعب ٣") + " - 3/4 on route.";
        assertEnglishTailInOrder(line, line.indexOf(" - 3/4"));
    }

    @Test void englishNameWithDigitsAndPunctuationStaysInOrder() {
        String line = "Turn: " + Bidi.isolate("Player 2!") + " (4) — 00:12:05";
        assertEnglishTailInOrder(line, 0);
    }

    // ---- input cleaning ------------------------------------------------------------------

    @Test void emptyAndNullGiveEmptyText() {
        assertEquals("", Bidi.isolate(null));
        assertEquals("", Bidi.isolate(""));
    }

    @Test void bidiControlCharactersInsideANameAreRemoved() {
        assertEquals("abcdef", Bidi.isolate("ab‮cd⁦ef‏"), "English spoof: cleaned, no markers");
        assertEquals(FSI + "שב" + PDI, Bidi.isolate("ש‮ב"), "Hebrew spoof: cleaned, then isolated");
        assertEquals("abcdef", Bidi.stripControls("ab‮cd⁦ef‏"));
    }

    @Test void scriptDetection() {
        assertTrue(Bidi.startsRightToLeft(HEBREW));
        assertTrue(Bidi.startsRightToLeft("  " + ARABIC));
        assertFalse(Bidi.startsRightToLeft("Maya " + HEBREW));
        assertFalse(Bidi.startsRightToLeft("123"));
        assertFalse(Bidi.startsRightToLeft(null));
        assertTrue(Bidi.containsRightToLeft("Maya " + HEBREW));
        assertTrue(Bidi.containsRightToLeft(ARABIC));
        assertFalse(Bidi.containsRightToLeft("Maya 123 !"));
        assertFalse(Bidi.containsRightToLeft(null));
        assertTrue(Bidi.containsArabic("Player " + ARABIC));
        assertFalse(Bidi.containsArabic(HEBREW));
        assertFalse(Bidi.containsArabic(null));
    }
}
